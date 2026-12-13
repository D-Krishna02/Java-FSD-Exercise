package com.ridehailing.service;

import com.ridehailing.exception.ActiveRideExistsException;
import com.ridehailing.exception.InvalidBookingException;
import com.ridehailing.exception.InvalidOtpException;
import com.ridehailing.exception.InvalidRideStatusException;
import com.ridehailing.exception.NoCaptainAvailableException;
import com.ridehailing.exception.OutOfServiceAreaException;
import com.ridehailing.exception.PaymentPendingException;
import com.ridehailing.exception.RideHailingException;
import com.ridehailing.model.common.Location;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.common.ServiceArea;
import com.ridehailing.model.payment.Payable;
import com.ridehailing.model.payment.PaymentMethod;
import com.ridehailing.model.payment.PaymentStatus;
import com.ridehailing.model.ride.CancellationReason;
import com.ridehailing.model.ride.FareEstimate;
import com.ridehailing.model.ride.FareReceipt;
import com.ridehailing.model.ride.OutstandingFee;
import com.ridehailing.model.ride.Ride;
import com.ridehailing.model.ride.RideRequest;
import com.ridehailing.model.ride.RideStatus;
import com.ridehailing.model.user.Captain;
import com.ridehailing.model.user.Customer;
import com.ridehailing.model.user.User;
import com.ridehailing.model.vehicle.VehicleType;
import com.ridehailing.notification.Notifier;
import com.ridehailing.notification.RideEvent;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Random;

/**
 * Orchestrates the full ride lifecycle: booking, matching, arrival, OTP, trip, payment, cancellations,
 * and notifications (polymorphically via Notifier without checking concrete types).
 */
public final class RideService {
    private static final double MIN_TRIP_KM = 0.5;
    private static final double MAX_TRIP_KM = 60.0;
    private static final double MAX_PICKUP_FROM_CUSTOMER_KM = 1.0;
    private static final long FREE_CANCEL_WINDOW_MINUTES = 2;
    private static final long NO_SHOW_WAIT_MINUTES = 5;

    private final MatchingService matchingService;
    private final FareService fareService;
    private final PaymentService paymentService;
    private final EarningsService earningsService;
    private final List<Notifier> notifiers;
    private final Random random;
    private final List<Ride> allRides = new ArrayList<>();

    public RideService(MatchingService matchingService,
                       FareService fareService,
                       PaymentService paymentService,
                       EarningsService earningsService,
                       List<Notifier> notifiers,
                       Random random) {
        this.matchingService = Objects.requireNonNull(matchingService);
        this.fareService = Objects.requireNonNull(fareService);
        this.paymentService = Objects.requireNonNull(paymentService);
        this.earningsService = Objects.requireNonNull(earningsService);
        this.notifiers = List.copyOf(Objects.requireNonNull(notifiers));
        this.random = Objects.requireNonNull(random);
    }

    private void notifyUser(User recipient, RideEvent event, String message) {
        if (recipient == null) return;
        for (Notifier notifier : notifiers) {
            if (notifier.handles(event)) {
                notifier.notify(recipient, event, message);
            }
        }
    }

    // Overloaded bookRide #1: defaults to CASH, no coupon
    public Ride bookRide(Customer customer, Location pickup, Location drop,
                         VehicleType vehicleType, int passengers, LocalDateTime now)
            throws RideHailingException {
        return bookRide(customer, pickup, drop, vehicleType, passengers, PaymentMethod.CASH, null, now);
    }

    // Overloaded bookRide #2: specified payment method, no coupon
    public Ride bookRide(Customer customer, Location pickup, Location drop,
                         VehicleType vehicleType, int passengers, PaymentMethod paymentMethod, LocalDateTime now)
            throws RideHailingException {
        return bookRide(customer, pickup, drop, vehicleType, passengers, paymentMethod, null, now);
    }

    // Overloaded bookRide #3: specified payment method + coupon
    public Ride bookRide(Customer customer, Location pickup, Location drop,
                         VehicleType vehicleType, int passengers, PaymentMethod paymentMethod,
                         String couponCode, LocalDateTime now)
            throws RideHailingException {
        Objects.requireNonNull(customer, "Customer cannot be null");
        Objects.requireNonNull(pickup, "Pickup cannot be null");
        Objects.requireNonNull(drop, "Drop cannot be null");
        Objects.requireNonNull(vehicleType, "VehicleType cannot be null");
        Objects.requireNonNull(paymentMethod, "PaymentMethod cannot be null");
        Objects.requireNonNull(now, "Time cannot be null");

        // Rule 1: Chennai Metro boundary
        ServiceArea.validateLocations(pickup, drop);

        // Rule 2: Trip distance between 0.5 km and 60 km
        double distKm = pickup.distanceTo(drop);
        if (distKm < MIN_TRIP_KM || distKm > MAX_TRIP_KM) {
            throw new InvalidBookingException(
                    String.format("Trip distance %.2f km must be between %.1f km and %.1f km",
                            distKm, MIN_TRIP_KM, MAX_TRIP_KM));
        }

        // Rule 3 & 4: Active ride or Payment Pending check
        for (Ride r : customer.getRideHistory()) {
            if (r.getStatus().isActive()) {
                throw new ActiveRideExistsException(
                        "Customer " + customer.getId() + " already has an active ride: " + r.getId());
            }
            if (r.getStatus() == RideStatus.PAYMENT_PENDING) {
                throw new PaymentPendingException(
                        "Customer " + customer.getId() + " has a pending payment on ride: " + r.getId());
            }
        }

        // Rule 5: Passenger capacity
        if (!vehicleType.canCarry(passengers)) {
            throw new InvalidBookingException(
                    vehicleType.getDisplayName() + " cannot carry " + passengers
                            + " passengers (max " + vehicleType.getSeats() + ")");
        }

        // Rule 6: Pickup within 1 km of customer
        if (customer.getLocation() == null || !customer.getLocation().isWithinKm(pickup, MAX_PICKUP_FROM_CUSTOMER_KM)) {
            throw new InvalidBookingException(
                    "Pickup " + pickup.getName() + " is more than 1 km from customer's current location");
        }

        // Rule 7: Coupon validation
        String normalizedCoupon = (couponCode == null || couponCode.isBlank()) ? null : couponCode.trim().toUpperCase();
        if (normalizedCoupon != null) {
            if (!"FIRSTRIDE".equals(normalizedCoupon)) {
                throw new InvalidBookingException("Unknown coupon code: " + normalizedCoupon);
            }
            if (customer.hasUsedCoupon(normalizedCoupon)) {
                throw new InvalidBookingException("Coupon " + normalizedCoupon + " has already been used");
            }
        }

        int openRequests = countOpenRequestsNear(pickup);
        int freeCaptains = matchingService.countFreeCaptainsNear(pickup, vehicleType, now);
        FareEstimate estimate = fareService.estimateFare(vehicleType, pickup, drop, now, openRequests, freeCaptains);

        RideRequest request = new RideRequest(customer, pickup, drop, vehicleType,
                passengers, paymentMethod, normalizedCoupon, now);
        Ride ride = new Ride(request, estimate.getSurgeMultiplier(), estimate, random);
        allRides.add(ride);
        customer.addRideToHistory(ride);
        notifyUser(customer, RideEvent.RIDE_BOOKED, "Booked " + ride.getId() + " (" + estimate + ")");

        try {
            Captain assigned = matchingService.dispatch(ride, now);
            notifyUser(customer, RideEvent.CAPTAIN_ASSIGNED,
                    "Captain " + assigned.getName() + " assigned for " + ride.getId());
            notifyUser(assigned, RideEvent.CAPTAIN_ASSIGNED,
                    "New ride " + ride.getId() + " from " + pickup.getName() + " to " + drop.getName());
        } catch (NoCaptainAvailableException ex) {
            notifyUser(customer, RideEvent.RIDE_CANCELLED,
                    "No captain available for " + ride.getId() + "; ride cancelled");
            throw ex;
        }
        return ride;
    }

    private int countOpenRequestsNear(Location pickup) {
        int count = 0;
        for (Ride r : allRides) {
            if (r.getStatus() == RideStatus.REQUESTED && r.getRequest().getPickup().isWithinKm(pickup, 3.0)) {
                count++;
            }
        }
        return count;
    }

    public void arriveAtPickup(Ride ride, LocalDateTime at) throws InvalidRideStatusException {
        if (ride.getCaptain() != null) {
            ride.getCaptain().reachPickup(ride.getRequest().getPickup());
        }
        ride.markArrived(at);
        notifyUser(ride.getRequest().getCustomer(), RideEvent.CAPTAIN_ARRIVED,
                "Captain " + ride.getCaptain().getName() + " arrived at " + ride.getRequest().getPickup().getName());
    }

    public void startRide(Ride ride, String enteredOtp, LocalDateTime at)
            throws InvalidRideStatusException, InvalidOtpException {
        double distKm = ride.getRequest().getPickup().distanceTo(ride.getCurrentDrop());
        boolean peak = ServiceArea.isPeakHour(at);
        boolean congested = ServiceArea.isCongestedZone(ride.getRequest().getPickup())
                || ServiceArea.isCongestedZone(ride.getCurrentDrop());
        long estMinutes = ride.getCaptain().getVehicle().travelMinutes(distKm, peak, congested);
        try {
            ride.start(enteredOtp, at, estMinutes);
            notifyUser(ride.getRequest().getCustomer(), RideEvent.RIDE_STARTED,
                    "Ride " + ride.getId() + " started");
        } catch (InvalidOtpException ex) {
            if (ex.getAttemptsLeft() == 0) {
                notifyUser(ride.getRequest().getCustomer(), RideEvent.RIDE_CANCELLED,
                        "Ride " + ride.getId() + " auto-cancelled due to 3 wrong OTP attempts");
                notifyUser(ride.getCaptain(), RideEvent.RIDE_CANCELLED,
                        "Ride " + ride.getId() + " auto-cancelled (OTP failed)");
            }
            throw ex;
        }
    }

    public void changeDestination(Ride ride, Location newDrop, LocalDateTime at)
            throws RideHailingException {
        ServiceArea.validateLocations(ride.getRequest().getPickup(), newDrop);
        double remainingDist = ride.getCaptain().getLocation().distanceTo(newDrop);
        boolean peak = ServiceArea.isPeakHour(at);
        boolean congested = ServiceArea.isCongestedZone(newDrop);
        long remMinutes = ride.getCaptain().getVehicle().travelMinutes(remainingDist, peak, congested);
        ride.changeDestination(newDrop, at, remMinutes);
        notifyUser(ride.getRequest().getCustomer(), RideEvent.DESTINATION_CHANGED,
                "Destination updated to " + newDrop.getName());
    }

    public void endEarly(Ride ride, LocalDateTime at) throws InvalidRideStatusException {
        ride.endEarly(at);
        notifyUser(ride.getRequest().getCustomer(), RideEvent.RIDE_ENDED_EARLY,
                "Ride " + ride.getId() + " ended early at " + ride.getCurrentDrop().getName());
    }

    public PaymentStatus completeAndPay(Ride ride, LocalDateTime at) throws RideHailingException {
        if (ride.getStatus() == RideStatus.COMPLETED) {
            throw new InvalidRideStatusException("Ride " + ride.getId() + " is already completed and cannot be paid twice");
        }
        if (ride.getStatus() == RideStatus.IN_PROGRESS) {
            ride.reachDestination(at);
            Customer customer = ride.getRequest().getCustomer();
            List<OutstandingFee> prevFees = customer.consumeOutstandingFees();
            FareReceipt receipt = fareService.buildReceipt(ride, ride.getCaptain().getVehicle(), prevFees);
            ride.attachReceipt(receipt);
            if (!receipt.getCouponDiscount().isZero() && receipt.getCouponCode() != null) {
                customer.markCouponUsed(receipt.getCouponCode());
            }
            customer.updateLocation(ride.getCurrentDrop());
            ride.getCaptain().finishRide(ride.getCurrentDrop(), at);
        }

        return attemptPayment(ride, ride.getRequest().getPaymentMethod(), at);
    }

    public PaymentStatus retryPayment(Ride ride, PaymentMethod method, LocalDateTime at)
            throws RideHailingException {
        if (ride.getStatus() == RideStatus.COMPLETED) {
            throw new InvalidRideStatusException("Ride " + ride.getId() + " is already completed");
        }
        if (ride.getStatus() != RideStatus.PAYMENT_PENDING) {
            throw new InvalidRideStatusException("Ride " + ride.getId() + " is not in PAYMENT_PENDING status");
        }
        return attemptPayment(ride, method, at);
    }

    private PaymentStatus attemptPayment(Ride ride, PaymentMethod method, LocalDateTime at)
            throws RideHailingException {
        Payable payable = paymentService.createPayable(method, ride.getRequest().getCustomer(), ride.getCaptain());
        try {
            PaymentStatus status = paymentService.processPayment(ride, payable, earningsService, at);
            if (status == PaymentStatus.SUCCESS) {
                notifyUser(ride.getRequest().getCustomer(), RideEvent.PAYMENT_SUCCESS,
                        "Payment succeeded for " + ride.getId() + ": " + payable.resultMessage());
                notifyUser(ride.getRequest().getCustomer(), RideEvent.RIDE_COMPLETED,
                        "Ride " + ride.getId() + " completed. Total: " + ride.getReceipt().getTotal());
                notifyUser(ride.getCaptain(), RideEvent.RIDE_COMPLETED,
                        "Ride " + ride.getId() + " completed. " + payable.resultMessage());
            } else {
                notifyUser(ride.getRequest().getCustomer(), RideEvent.PAYMENT_FAILED,
                        "Payment failed for " + ride.getId() + ": " + payable.resultMessage());
            }
            return status;
        } catch (RideHailingException ex) {
            notifyUser(ride.getRequest().getCustomer(), RideEvent.PAYMENT_FAILED,
                    "Payment failed for " + ride.getId() + ": " + ex.getMessage());
            throw ex;
        }
    }

    public Money cancelByCustomer(Ride ride, LocalDateTime at) throws InvalidRideStatusException {
        if (!ride.getStatus().canBeCancelled()) {
            throw new InvalidRideStatusException("Cannot cancel ride in status " + ride.getStatus());
        }
        Money fee = Money.ZERO;
        if (ride.getStatus() == RideStatus.CAPTAIN_ARRIVED) {
            fee = ride.getRequest().getVehicleType().getLateCancelFee();
        } else if (ride.getStatus() == RideStatus.CAPTAIN_ASSIGNED) {
            long minsSinceAssign = Duration.between(ride.getAssignedAt(), at).toMinutes();
            if (minsSinceAssign > FREE_CANCEL_WINDOW_MINUTES) {
                fee = ride.getRequest().getVehicleType().getLateCancelFee();
            }
        }
        Captain lostCaptain = ride.getCaptain();
        ride.cancel(CancellationReason.CUSTOMER_CHANGED_PLANS, CancellationReason.Party.CUSTOMER, fee, at);
        if (!fee.isZero() && lostCaptain != null) {
            ride.getRequest().getCustomer().addOutstandingFee(
                    new OutstandingFee(ride.getId(), lostCaptain, fee, CancellationReason.CUSTOMER_CHANGED_PLANS));
        }
        notifyUser(ride.getRequest().getCustomer(), RideEvent.RIDE_CANCELLED,
                "Ride " + ride.getId() + " cancelled (fee " + fee + ")");
        if (lostCaptain != null) {
            notifyUser(lostCaptain, RideEvent.RIDE_CANCELLED,
                    "Customer cancelled " + ride.getId() + " (fee credited on next ride: " + fee + ")");
        }
        return fee;
    }

    public Money cancelNoShowByCaptain(Ride ride, LocalDateTime at) throws InvalidRideStatusException {
        if (ride.getStatus() != RideStatus.CAPTAIN_ARRIVED) {
            throw new InvalidRideStatusException("No-show cancel requires CAPTAIN_ARRIVED, current: " + ride.getStatus());
        }
        long waited = Duration.between(ride.getArrivedAt(), at).toMinutes();
        if (waited < NO_SHOW_WAIT_MINUTES) {
            throw new IllegalStateException("Captain must wait at least 5 minutes before marking no-show (waited "
                    + waited + " min)");
        }
        Captain captain = ride.getCaptain();
        Money fee = ride.getRequest().getVehicleType().getNoShowFee();
        ride.cancel(CancellationReason.CUSTOMER_NO_SHOW, CancellationReason.Party.CAPTAIN, fee, at);
        ride.getRequest().getCustomer().addOutstandingFee(
                new OutstandingFee(ride.getId(), captain, fee, CancellationReason.CUSTOMER_NO_SHOW));
        notifyUser(ride.getRequest().getCustomer(), RideEvent.RIDE_CANCELLED,
                "Ride " + ride.getId() + " cancelled due to no-show (fee " + fee + " added to next ride)");
        notifyUser(captain, RideEvent.RIDE_CANCELLED,
                "Marked no-show for " + ride.getId() + " (fee " + fee + ")");
        return fee;
    }

    public void cancelByCaptainAndRematch(Ride ride, LocalDateTime at)
            throws InvalidRideStatusException, NoCaptainAvailableException {
        ride.releaseCaptainAndRequeue(at);
        Captain newCaptain = matchingService.dispatch(ride, at);
        notifyUser(ride.getRequest().getCustomer(), RideEvent.CAPTAIN_ASSIGNED,
                "New captain " + newCaptain.getName() + " assigned for " + ride.getId());
    }

    public List<Ride> allRides() {
        return List.copyOf(allRides);
    }
}

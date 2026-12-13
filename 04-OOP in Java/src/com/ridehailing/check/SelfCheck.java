package com.ridehailing.check;

import com.ridehailing.exception.ActiveRideExistsException;
import com.ridehailing.exception.CaptainBusyException;
import com.ridehailing.exception.InsufficientWalletBalanceException;
import com.ridehailing.exception.InvalidBookingException;
import com.ridehailing.exception.InvalidOtpException;
import com.ridehailing.exception.InvalidRideStatusException;
import com.ridehailing.exception.RideHailingException;
import com.ridehailing.model.common.ChennaiPlaces;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.payment.PaymentMethod;
import com.ridehailing.model.payment.PaymentStatus;
import com.ridehailing.model.ride.CancellationReason;
import com.ridehailing.model.ride.FareReceipt;
import com.ridehailing.model.ride.OutstandingFee;
import com.ridehailing.model.ride.Ride;
import com.ridehailing.model.ride.RideStatus;
import com.ridehailing.model.user.Captain;
import com.ridehailing.model.user.Customer;
import com.ridehailing.model.vehicle.Auto;
import com.ridehailing.model.vehicle.Bike;
import com.ridehailing.model.vehicle.CabEconomy;
import com.ridehailing.model.vehicle.Vehicle;
import com.ridehailing.model.vehicle.VehicleType;
import com.ridehailing.notification.NotificationLog;
import com.ridehailing.notification.PushNotifier;
import com.ridehailing.notification.RideEvent;
import com.ridehailing.notification.SmsNotifier;
import com.ridehailing.notification.WhatsAppNotifier;
import com.ridehailing.service.CaptainService;
import com.ridehailing.service.CustomerService;
import com.ridehailing.service.EarningsService;
import com.ridehailing.service.FareService;
import com.ridehailing.service.MatchingService;
import com.ridehailing.service.PaymentService;
import com.ridehailing.service.RatingService;
import com.ridehailing.service.RideService;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Random;

/**
 * Automated self-check runner covering all 25+ required assertions.
 */
public final class SelfCheck {
    private static int passed = 0;
    private static int failed = 0;

    private static void check(String name, boolean condition) {
        if (condition) {
            passed++;
            System.out.println("[PASS] " + name);
        } else {
            failed++;
            System.out.println("[FAIL] " + name);
        }
    }

    public static void main(String[] args) {
        System.out.println("=== RUNNING SELF CHECKS ===");

        // 1. Money.of("10.005") -> ₹10.01
        check("1. Money rounding HALF_UP (10.005 -> ₹10.01)",
                "₹10.01".equals(Money.of("10.005").toString()));

        // 2. Money.of(10).minus(Money.of(20)) -> IllegalArgumentException
        boolean threwNegMoney = false;
        try {
            Money.of(10).minus(Money.of(20));
        } catch (IllegalArgumentException e) {
            threwNegMoney = true;
        }
        check("2. Negative Money throws IllegalArgumentException", threwNegMoney);

        // 3. Invalid TN plate -> IllegalArgumentException
        boolean threwPlate = false;
        try {
            new Bike("KA-01-AB-1234", "Splendor");
        } catch (IllegalArgumentException e) {
            threwPlate = true;
        }
        check("3. Non-TN plate throws IllegalArgumentException", threwPlate);

        // 4. Bike, 1 km, 3 min -> Minimum fare ₹25.00
        Vehicle bike = new Bike("TN-01-AB-1234", "Splendor");
        check("4. Bike minimum fare ₹25.00",
                Money.of(25).equals(bike.calculateBaseFare(1.0, 3)));

        // 5. Worked Example 1: Day ride, Cab Economy, 10 km, 25 min, no surge -> ₹238.88
        Vehicle cabEco = new CabEconomy("TN-01-AB-5678", "Dzire");
        Money ex1Base = cabEco.calculateBaseFare(10.0, 25);
        FareReceipt ex1Receipt = new FareReceipt(
                "RIDE-EX1", VehicleType.CAB_ECONOMY, 10.0, 25, 0,
                ex1Base, BigDecimal.ONE, false, null, cabEco.minimumFare(), List.of());
        check("5. Worked Example 1 total ₹238.88",
                Money.of("238.88").equals(ex1Receipt.getTotal()));

        // 6. Worked Example 2: Night Auto, 8 km, 20 min, surge 1.2, waited 6 min, FIRSTRIDE, ₹25 old no-show fee -> ₹178.00
        Vehicle auto = new Auto("TN-02-CD-1111", "Bajaj RE");
        Captain dummyNoShowCap = new Captain("Raju", "+91 98400 00001", auto);
        Money ex2Base = auto.calculateBaseFare(8.0, 20);
        FareReceipt ex2Receipt = new FareReceipt(
                "RIDE-EX2", VehicleType.AUTO, 8.0, 20, 6,
                ex2Base, new BigDecimal("1.2"), true, "FIRSTRIDE", auto.minimumFare(),
                List.of(new OutstandingFee("RIDE-OLD", dummyNoShowCap, Money.of(25), CancellationReason.CUSTOMER_NO_SHOW)));
        check("6. Worked Example 2 total ₹178.00",
                Money.of("178.00").equals(ex2Receipt.getTotal()));

        // 7. Surge: peak, hotspot, 4 open requests, 2 free captains -> 1.8
        FareService fareService = new FareService();
        check("7. Surge peak+hotspot (4 req, 2 cap) = 1.8",
                new BigDecimal("1.8").equals(fareService.calculateSurge(true, true, 4, 2)));

        // 8. Surge with 0 free captains at 3 PM -> 1.5
        check("8. Surge 0 free captains off-peak = 1.5",
                new BigDecimal("1.5").equals(fareService.calculateSurge(false, false, 0, 0)));

        // Shared service setup for behavioral checks 9..25
        Random rng = new Random(100L);
        CustomerService cs = new CustomerService();
        CaptainService capSvc = new CaptainService();
        MatchingService ms = new MatchingService(capSvc);
        PaymentService ps = new PaymentService(rng);
        EarningsService es = new EarningsService();
        RatingService rs = new RatingService(capSvc);
        NotificationLog log = new NotificationLog();
        RideService rideSvc = new RideService(ms, fareService, ps, es,
                List.of(new PushNotifier(log), new SmsNotifier(log), new WhatsAppNotifier(log)), rng);

        LocalDateTime t0 = LocalDateTime.of(2026, 12, 13, 14, 0);
        Customer c1 = cs.register("Anand", "+91 98401 55555", ChennaiPlaces.EGMORE, "anand@okhdfcbank", Money.of(50));
        Customer c2 = cs.register("Bala", "+91 98401 66666", ChennaiPlaces.EGMORE, "bala@okicici", Money.of(500));
        Captain cap1 = capSvc.register("Gopi", "+91 98402 55555", new Auto("TN-05-AA-5555", "Bajaj"));
        capSvc.verifyKyc(cap1);
        try {
            capSvc.goOnline(cap1, ChennaiPlaces.EGMORE, t0);
        } catch (RideHailingException e) {
            throw new RuntimeException(e);
        }

        // 9. Booking with an active ride -> ActiveRideExistsException
        Ride activeRide = null;
        boolean threwActive = false;
        try {
            activeRide = rideSvc.bookRide(c1, ChennaiPlaces.EGMORE, ChennaiPlaces.T_NAGAR,
                    VehicleType.AUTO, 1, PaymentMethod.WALLET, t0);
            rideSvc.bookRide(c1, ChennaiPlaces.EGMORE, ChennaiPlaces.ADYAR,
                    VehicleType.AUTO, 1, PaymentMethod.WALLET, t0);
        } catch (ActiveRideExistsException e) {
            threwActive = true;
        } catch (RideHailingException e) {
            // unexpected
        }
        check("9. Booking with active ride throws ActiveRideExistsException", threwActive);

        // 10. 4 passengers on an Auto -> InvalidBookingException
        boolean threwSeats = false;
        try {
            rideSvc.bookRide(c2, ChennaiPlaces.EGMORE, ChennaiPlaces.T_NAGAR,
                    VehicleType.AUTO, 4, PaymentMethod.CASH, t0);
        } catch (InvalidBookingException e) {
            threwSeats = true;
        } catch (RideHailingException e) {
            // unexpected
        }
        check("10. 4 passengers on Auto throws InvalidBookingException", threwSeats);

        // 11. Calling start() while CAPTAIN_ASSIGNED -> InvalidRideStatusException
        boolean threwStartEarly = false;
        try {
            rideSvc.startRide(activeRide, activeRide.revealOtpTo(c1), t0);
        } catch (InvalidRideStatusException e) {
            threwStartEarly = true;
        } catch (RideHailingException e) {
            // unexpected
        }
        check("11. start() while CAPTAIN_ASSIGNED throws InvalidRideStatusException", threwStartEarly);

        // 19. Captain on a ride calls goOffline() -> CaptainBusyException
        boolean threwCapBusy = false;
        try {
            capSvc.goOffline(cap1);
        } catch (CaptainBusyException e) {
            threwCapBusy = true;
        }
        check("19. Captain on ride calling goOffline() throws CaptainBusyException", threwCapBusy);

        // 22. Another customer asks for the OTP -> IllegalArgumentException
        boolean threwWrongCustOtp = false;
        try {
            activeRide.revealOtpTo(c2);
        } catch (IllegalArgumentException e) {
            threwWrongCustOtp = true;
        }
        check("22. Another customer asking for OTP throws IllegalArgumentException", threwWrongCustOtp);

        // 15. Customer cancels within 2 min -> Fee ₹0
        Money cancelFee = Money.of(99);
        try {
            cancelFee = rideSvc.cancelByCustomer(activeRide, t0.plusMinutes(1));
        } catch (RideHailingException e) {
            // unexpected
        }
        check("15. Customer cancel within 2 min has ₹0 fee", Money.ZERO.equals(cancelFee));

        // 20. Rating a cancelled ride -> InvalidRideStatusException
        boolean threwRateCancelled = false;
        try {
            rs.rateCaptain(activeRide, c1, 5);
        } catch (InvalidRideStatusException e) {
            threwRateCancelled = true;
        }
        check("20. Rating a cancelled ride throws InvalidRideStatusException", threwRateCancelled);

        // 13. Third wrong OTP -> Ride CANCELLED with OTP_FAILED, fee ₹0
        Ride otpRide = null;
        try {
            otpRide = rideSvc.bookRide(c2, ChennaiPlaces.EGMORE, ChennaiPlaces.T_NAGAR,
                    VehicleType.AUTO, 1, PaymentMethod.WALLET, t0.plusMinutes(5));
            LocalDateTime arr = otpRide.getExpectedArrivalTime();
            rideSvc.arriveAtPickup(otpRide, arr);
            for (int i = 0; i < 3; i++) {
                try {
                    rideSvc.startRide(otpRide, "0000", arr.plusMinutes(1));
                } catch (InvalidOtpException ignored) {}
            }
        } catch (RideHailingException e) {
            // unexpected
        }
        check("13. Third wrong OTP auto-cancels with OTP_FAILED and ₹0 fee",
                otpRide != null && otpRide.getStatus() == RideStatus.CANCELLED
                        && otpRide.getCancellationReason() == CancellationReason.OTP_FAILED
                        && Money.ZERO.equals(otpRide.getCancellationFee()));

        // 12 & 14. Cancelling IN_PROGRESS ride throws; changing destination twice throws
        Ride tripRide = null;
        boolean threwCancelInProgress = false;
        boolean threwSecondDestChange = false;
        try {
            tripRide = rideSvc.bookRide(c2, ChennaiPlaces.EGMORE, ChennaiPlaces.TAMBARAM,
                    VehicleType.AUTO, 1, PaymentMethod.WALLET, t0.plusMinutes(10));
            LocalDateTime arr = tripRide.getExpectedArrivalTime();
            rideSvc.arriveAtPickup(tripRide, arr);
            rideSvc.startRide(tripRide, tripRide.revealOtpTo(c2), arr.plusMinutes(1));

            try {
                rideSvc.cancelByCustomer(tripRide, arr.plusMinutes(2));
            } catch (InvalidRideStatusException e) {
                threwCancelInProgress = true;
            }

            rideSvc.changeDestination(tripRide, ChennaiPlaces.CHROMEPET, arr.plusMinutes(3));
            try {
                rideSvc.changeDestination(tripRide, ChennaiPlaces.ADYAR, arr.plusMinutes(4));
            } catch (IllegalStateException e) {
                threwSecondDestChange = true;
            }

            rideSvc.completeAndPay(tripRide, tripRide.getExpectedDropTime());
        } catch (RideHailingException e) {
            // unexpected
        }
        check("12. Cancelling IN_PROGRESS ride throws InvalidRideStatusException", threwCancelInProgress);
        check("14. Changing destination twice throws IllegalStateException", threwSecondDestChange);

        // 17. Paying a COMPLETED ride again -> InvalidRideStatusException
        boolean threwPayTwice = false;
        try {
            rideSvc.completeAndPay(tripRide, tripRide.getCompletedAt().plusMinutes(1));
        } catch (InvalidRideStatusException e) {
            threwPayTwice = true;
        } catch (RideHailingException e) {
            // unexpected
        }
        check("17. Paying COMPLETED ride again throws InvalidRideStatusException", threwPayTwice);

        // 16. Wallet ₹50, fare ₹238.88 -> InsufficientWalletBalanceException, balance still ₹50
        boolean threwLowWallet = false;
        try {
            c1.debitWallet(Money.of("238.88"));
        } catch (InsufficientWalletBalanceException e) {
            threwLowWallet = true;
        }
        check("16. Low wallet throws InsufficientWalletBalanceException & keeps ₹50",
                threwLowWallet && Money.of(50).equals(c1.getWalletBalance()));

        // 18. Captain with ₹540 dues on a cash ride -> Not eligible
        Captain highDuesCap = capSvc.registerExisting("Siva", "+91 98402 77777",
                new Auto("TN-07-ZZ-7777", "Bajaj"), 60.0, 0, 0, Money.of(540));
        capSvc.verifyKyc(highDuesCap);
        try {
            capSvc.goOnline(highDuesCap, ChennaiPlaces.EGMORE, t0);
        } catch (RideHailingException ignored) {}
        Ride dummyCashRide = new Ride(
                new com.ridehailing.model.ride.RideRequest(c1, ChennaiPlaces.EGMORE, ChennaiPlaces.T_NAGAR,
                        VehicleType.AUTO, 1, PaymentMethod.CASH, null, t0),
                BigDecimal.ONE,
                fareService.estimateFare(VehicleType.AUTO, ChennaiPlaces.EGMORE, ChennaiPlaces.T_NAGAR, t0, 0, 1),
                rng);
        String reason = ms.ineligibilityReason(highDuesCap, dummyCashRide, t0);
        check("18. Captain with ₹540 dues not eligible for cash ride",
                reason != null && reason.contains("blocked for cash"));

        // 21. SmsNotifier.handles(RIDE_STARTED) -> false
        SmsNotifier sms = new SmsNotifier(log);
        check("21. SmsNotifier.handles(RIDE_STARTED) is false", !sms.handles(RideEvent.RIDE_STARTED));

        // 23. getRideHistory().add(...) -> UnsupportedOperationException
        boolean threwUnmod = false;
        try {
            c1.getRideHistory().add(dummyCashRide);
        } catch (UnsupportedOperationException e) {
            threwUnmod = true;
        }
        check("23. getRideHistory() is unmodifiable", threwUnmod);

        // 24. Two Money.of(20) objects -> equals is true
        check("24. Two Money.of(20) objects are equal", Money.of(20).equals(Money.of("20.00")));

        // 25. End of the day -> EarningsService.isBalanced() is true
        check("25. EarningsService.isBalanced() is true", es.isBalanced());

        // 26. Worked Example 3 cash split & dues check
        Captain ex3Cap = capSvc.register("Mani", "+91 98402 88888", auto);
        Ride ex3Ride = new Ride(
                new com.ridehailing.model.ride.RideRequest(c2, ChennaiPlaces.EGMORE, ChennaiPlaces.T_NAGAR,
                        VehicleType.AUTO, 1, PaymentMethod.CASH, "FIRSTRIDE", t0),
                new BigDecimal("1.2"),
                fareService.estimateFare(VehicleType.AUTO, ChennaiPlaces.EGMORE, ChennaiPlaces.T_NAGAR, t0, 0, 1),
                rng);
        try {
            capSvc.verifyKyc(ex3Cap);
            capSvc.goOnline(ex3Cap, ChennaiPlaces.EGMORE, t0);
            ex3Cap.acceptRide(ex3Ride.getId(), t0);
            ex3Ride.assignCaptain(ex3Cap, t0, t0.plusMinutes(2));
            ex3Ride.attachReceipt(ex2Receipt);
            es.recordRidePayment(ex3Ride, PaymentMethod.CASH, t0);
        } catch (RideHailingException e) {
            throw new RuntimeException(e);
        }
        check("26. Worked Example 3 cash dues added = ₹62.38 & books balanced",
                Money.of("62.38").equals(ex3Cap.getDuesOwed()) && es.isBalanced());

        System.out.println("\n=== SUMMARY: " + passed + " PASSED, " + failed + " FAILED ===");
        if (failed > 0) {
            System.exit(1);
        }
    }
}

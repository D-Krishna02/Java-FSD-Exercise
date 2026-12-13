package com.ridehailing.model.ride;

import com.ridehailing.exception.InvalidOtpException;
import com.ridehailing.exception.InvalidRideStatusException;
import com.ridehailing.model.common.Location;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.payment.PaymentMethod;
import com.ridehailing.model.user.Captain;
import com.ridehailing.model.user.Customer;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.Set;

/**
 * Core Ride entity with encapsulated state machine (no setStatus() setter).
 * Demonstrates aggregation (references Customer and Captain) and entity equality by ID.
 */
public final class Ride {
    private static int nextId = 5001;
    private static final double ARRIVAL_RADIUS_METERS = 100.0;
    private static final int MAX_OTP_ATTEMPTS = 3;

    private final String id;
    private final RideRequest request;
    private final String otp;
    private final BigDecimal lockedSurge;
    private final FareEstimate fareEstimate;

    private RideStatus status;
    private Captain captain;
    private Location currentLegStart;
    private Location currentDrop;
    private double completedLegsDistanceKm;
    private boolean destinationChanged;
    private boolean endedEarly;

    private LocalDateTime assignedAt;
    private LocalDateTime expectedArrivalTime;
    private LocalDateTime arrivedAt;
    private LocalDateTime startedAt;
    private LocalDateTime expectedDropTime;
    private LocalDateTime reachedDestinationAt;
    private LocalDateTime completedAt;
    private long waitingMinutes;
    private int wrongOtpAttempts;

    private FareReceipt receipt;
    private PaymentMethod paidMethod;
    private CancellationReason cancellationReason;
    private CancellationReason.Party cancelledBy;
    private Money cancellationFee = Money.ZERO;

    private boolean ratedByCustomer;
    private boolean ratedByCaptain;

    private final List<TimelineEntry> timeline = new ArrayList<>();
    private final Set<String> excludedCaptainIds = new HashSet<>();

    public Ride(RideRequest request, BigDecimal lockedSurge, FareEstimate fareEstimate, Random random) {
        this.id = "RIDE-" + (nextId++);
        this.request = Objects.requireNonNull(request, "RideRequest cannot be null");
        this.lockedSurge = Objects.requireNonNull(lockedSurge, "Locked surge cannot be null");
        this.fareEstimate = Objects.requireNonNull(fareEstimate, "FareEstimate cannot be null");
        Objects.requireNonNull(random, "Random cannot be null");
        this.otp = String.format("%04d", 1000 + random.nextInt(9000));
        this.status = RideStatus.REQUESTED;
        this.currentLegStart = request.getPickup();
        this.currentDrop = request.getDrop();
        recordTimeline(request.getRequestedAt(), RideStatus.REQUESTED,
                "Ride requested by " + request.getCustomer().getName()
                        + " (" + request.getPickup().getName() + " -> " + request.getDrop().getName()
                        + ", surge " + lockedSurge + "x)");
    }

    private void recordTimeline(LocalDateTime at, RideStatus st, String note) {
        timeline.add(new TimelineEntry(at, st, note));
    }

    public String getId() { return id; }
    public RideRequest getRequest() { return request; }
    public BigDecimal getLockedSurge() { return lockedSurge; }
    public FareEstimate getFareEstimate() { return fareEstimate; }
    public RideStatus getStatus() { return status; }
    public Captain getCaptain() { return captain; }
    public Location getCurrentDrop() { return currentDrop; }
    public LocalDateTime getAssignedAt() { return assignedAt; }
    public LocalDateTime getExpectedArrivalTime() { return expectedArrivalTime; }
    public LocalDateTime getArrivedAt() { return arrivedAt; }
    public LocalDateTime getStartedAt() { return startedAt; }
    public LocalDateTime getExpectedDropTime() { return expectedDropTime; }
    public LocalDateTime getReachedDestinationAt() { return reachedDestinationAt; }
    public LocalDateTime getCompletedAt() { return completedAt; }
    public long getWaitingMinutes() { return waitingMinutes; }
    public FareReceipt getReceipt() { return receipt; }
    public PaymentMethod getPaidMethod() { return paidMethod; }
    public CancellationReason getCancellationReason() { return cancellationReason; }
    public CancellationReason.Party getCancelledBy() { return cancelledBy; }
    public Money getCancellationFee() { return cancellationFee; }
    public boolean isRatedByCustomer() { return ratedByCustomer; }
    public boolean isRatedByCaptain() { return ratedByCaptain; }

    public void addExcludedCaptain(Captain c) {
        if (c != null) {
            excludedCaptainIds.add(c.getId());
        }
    }

    public boolean isCaptainExcluded(Captain c) {
        return c != null && excludedCaptainIds.contains(c.getId());
    }

    public String revealOtpTo(Customer requester) {
        if (!request.getCustomer().equals(requester)) {
            throw new IllegalArgumentException("Only the ride's own customer may view the OTP");
        }
        return otp;
    }

    public void assignCaptain(Captain captain, LocalDateTime at, LocalDateTime eta)
            throws InvalidRideStatusException {
        if (status != RideStatus.REQUESTED) {
            throw new InvalidRideStatusException("Cannot assign captain in status " + status);
        }
        Objects.requireNonNull(captain, "Captain cannot be null");
        Objects.requireNonNull(at, "Assignment time cannot be null");
        Objects.requireNonNull(eta, "ETA cannot be null");
        if (captain.getVehicle().getType() != request.getVehicleType()) {
            throw new IllegalArgumentException("Captain vehicle type " + captain.getVehicle().getType()
                    + " does not match requested " + request.getVehicleType());
        }
        this.captain = captain;
        this.assignedAt = at;
        this.expectedArrivalTime = eta;
        this.status = RideStatus.CAPTAIN_ASSIGNED;
        recordTimeline(at, RideStatus.CAPTAIN_ASSIGNED,
                "Captain " + captain.getName() + " (" + captain.getId() + ") assigned, ETA " + eta.toLocalTime());
    }

    public void releaseCaptainAndRequeue(LocalDateTime at) throws InvalidRideStatusException {
        if (status != RideStatus.CAPTAIN_ASSIGNED && status != RideStatus.CAPTAIN_ARRIVED) {
            throw new InvalidRideStatusException("Cannot release captain in status " + status);
        }
        if (this.captain != null) {
            excludedCaptainIds.add(this.captain.getId());
            this.captain.releaseFromCancelledRide(at);
            recordTimeline(at, RideStatus.REQUESTED,
                    "Captain " + this.captain.getName() + " cancelled; ride returned to matching");
            this.captain = null;
        }
        this.assignedAt = null;
        this.expectedArrivalTime = null;
        this.arrivedAt = null;
        this.status = RideStatus.REQUESTED;
    }

    public void markArrived(LocalDateTime at) throws InvalidRideStatusException {
        if (status != RideStatus.CAPTAIN_ASSIGNED) {
            throw new InvalidRideStatusException("Cannot mark arrived in status " + status);
        }
        Objects.requireNonNull(at, "Arrival time cannot be null");
        if (at.isBefore(expectedArrivalTime)) {
            throw new IllegalStateException("Captain cannot arrive before ETA (" + expectedArrivalTime
                    + ") — no teleporting");
        }
        if (captain.getLocation() == null
                || !captain.getLocation().isWithinMeters(request.getPickup(), ARRIVAL_RADIUS_METERS)) {
            throw new IllegalStateException("Captain must be within 100m of pickup to mark arrived");
        }
        this.arrivedAt = at;
        this.status = RideStatus.CAPTAIN_ARRIVED;
        recordTimeline(at, RideStatus.CAPTAIN_ARRIVED,
                "Captain arrived at " + request.getPickup().getName());
    }

    public void start(String enteredOtp, LocalDateTime at, long estimatedTripMinutes)
            throws InvalidRideStatusException, InvalidOtpException {
        if (status != RideStatus.CAPTAIN_ARRIVED) {
            throw new InvalidRideStatusException("Cannot start ride in status " + status);
        }
        Objects.requireNonNull(at, "Start time cannot be null");
        if (!this.otp.equals(enteredOtp)) {
            this.wrongOtpAttempts++;
            int left = MAX_OTP_ATTEMPTS - this.wrongOtpAttempts;
            if (left <= 0) {
                this.status = RideStatus.CANCELLED;
                this.cancellationReason = CancellationReason.OTP_FAILED;
                this.cancelledBy = CancellationReason.Party.SYSTEM;
                this.cancellationFee = Money.ZERO;
                if (this.captain != null) {
                    this.captain.releaseFromCancelledRide(at);
                }
                recordTimeline(at, RideStatus.CANCELLED, "Auto-cancelled after 3 wrong OTP attempts (fee ₹0.00)");
                throw new InvalidOtpException("3 wrong OTP attempts — ride auto-cancelled", 0);
            }
            recordTimeline(at, RideStatus.CAPTAIN_ARRIVED, "Wrong OTP entered (" + left + " attempts left)");
            throw new InvalidOtpException("Invalid OTP. Attempts left: " + left, left);
        }

        this.startedAt = at;
        this.waitingMinutes = Math.max(0L, Duration.between(this.arrivedAt, at).toMinutes());
        this.expectedDropTime = at.plusMinutes(Math.max(1L, estimatedTripMinutes));
        this.status = RideStatus.IN_PROGRESS;
        recordTimeline(at, RideStatus.IN_PROGRESS,
                "Trip started after OTP verification (waited " + waitingMinutes + " min)");
    }

    public void changeDestination(Location newDrop, LocalDateTime at, long remainingMinutes)
            throws InvalidRideStatusException {
        if (status != RideStatus.IN_PROGRESS) {
            throw new InvalidRideStatusException("Cannot change destination in status " + status);
        }
        if (destinationChanged) {
            throw new IllegalStateException("Destination can only be changed once per ride");
        }
        Objects.requireNonNull(newDrop, "New drop cannot be null");
        Objects.requireNonNull(at, "Time cannot be null");

        double fraction = elapsedFraction(at);
        Location midpoint = currentLegStart.pointTowards(currentDrop, fraction, "En-route near " + newDrop.getName());
        this.completedLegsDistanceKm += currentLegStart.distanceTo(midpoint);
        this.currentLegStart = midpoint;
        this.currentDrop = newDrop;
        this.destinationChanged = true;
        this.expectedDropTime = at.plusMinutes(Math.max(1L, remainingMinutes));
        if (captain != null) {
            captain.updateEnRouteLocation(midpoint);
        }
        recordTimeline(at, RideStatus.IN_PROGRESS,
                "Destination changed to " + newDrop.getName() + " from " + midpoint.getName());
    }

    public void endEarly(LocalDateTime at) throws InvalidRideStatusException {
        if (status != RideStatus.IN_PROGRESS) {
            throw new InvalidRideStatusException("Cannot end ride early in status " + status);
        }
        Objects.requireNonNull(at, "Time cannot be null");

        double fraction = Math.max(0.25, elapsedFraction(at));
        Location stopPoint = currentLegStart.pointTowards(currentDrop, fraction,
                "Early drop (" + currentLegStart.getName() + "->" + currentDrop.getName() + ")");
        this.completedLegsDistanceKm += currentLegStart.distanceTo(stopPoint);
        this.currentLegStart = stopPoint;
        this.currentDrop = stopPoint;
        this.expectedDropTime = at;
        this.reachedDestinationAt = at;
        this.endedEarly = true;
        if (captain != null) {
            captain.updateEnRouteLocation(stopPoint);
        }
        recordTimeline(at, RideStatus.IN_PROGRESS,
                String.format("Ride ended early at %s (%.2f km travelled)", stopPoint.getName(), actualDistanceKm()));
    }

    public void reachDestination(LocalDateTime at) throws InvalidRideStatusException {
        if (status != RideStatus.IN_PROGRESS) {
            throw new InvalidRideStatusException("Cannot reach destination in status " + status);
        }
        Objects.requireNonNull(at, "Time cannot be null");
        if (at.isBefore(expectedDropTime)) {
            throw new IllegalStateException("Cannot reach destination before expected drop time ("
                    + expectedDropTime + ") — no teleporting");
        }
        if (reachedDestinationAt == null) {
            this.completedLegsDistanceKm += currentLegStart.distanceTo(currentDrop);
            this.currentLegStart = currentDrop;
            this.reachedDestinationAt = at;
            recordTimeline(at, RideStatus.IN_PROGRESS,
                    String.format("Reached %s (%.2f km)", currentDrop.getName(), actualDistanceKm()));
        }
    }

    public double actualDistanceKm() {
        if (reachedDestinationAt != null || endedEarly) {
            return completedLegsDistanceKm;
        }
        return completedLegsDistanceKm + currentLegStart.distanceTo(currentDrop);
    }

    public long actualDurationMinutes() {
        if (startedAt == null) {
            return 0L;
        }
        LocalDateTime end = reachedDestinationAt != null ? reachedDestinationAt : expectedDropTime;
        if (end == null) {
            return 0L;
        }
        return Math.max(1L, Duration.between(startedAt, end).toMinutes());
    }

    private double elapsedFraction(LocalDateTime at) {
        if (startedAt == null || expectedDropTime == null) {
            return 0.5;
        }
        long total = Math.max(1L, Duration.between(startedAt, expectedDropTime).toMinutes());
        long elapsed = Math.max(0L, Duration.between(startedAt, at).toMinutes());
        return Math.min(0.9, Math.max(0.1, (double) elapsed / total));
    }

    public void attachReceipt(FareReceipt receipt) {
        this.receipt = Objects.requireNonNull(receipt, "Receipt cannot be null");
    }

    public void markPaymentPending(String reason, LocalDateTime at) throws InvalidRideStatusException {
        if (status != RideStatus.IN_PROGRESS && status != RideStatus.PAYMENT_PENDING) {
            throw new InvalidRideStatusException("Cannot mark payment pending in status " + status);
        }
        this.status = RideStatus.PAYMENT_PENDING;
        recordTimeline(at, RideStatus.PAYMENT_PENDING, "Payment pending: " + reason);
    }

    public void complete(PaymentMethod method, LocalDateTime at) throws InvalidRideStatusException {
        if (status != RideStatus.IN_PROGRESS && status != RideStatus.PAYMENT_PENDING) {
            throw new InvalidRideStatusException("Cannot complete ride in status " + status);
        }
        if (receipt == null) {
            throw new IllegalStateException("FareReceipt must be generated before completing ride");
        }
        this.paidMethod = Objects.requireNonNull(method, "PaymentMethod cannot be null");
        this.completedAt = Objects.requireNonNull(at, "Completion time cannot be null");
        this.status = RideStatus.COMPLETED;
        recordTimeline(at, RideStatus.COMPLETED,
                "Ride completed; paid " + receipt.getTotal() + " via " + method.getLabel());
    }

    public void cancel(CancellationReason reason, CancellationReason.Party party, Money fee, LocalDateTime at)
            throws InvalidRideStatusException {
        if (!status.canBeCancelled()) {
            throw new InvalidRideStatusException("Ride in status " + status + " cannot be cancelled");
        }
        Objects.requireNonNull(reason, "CancellationReason cannot be null");
        Objects.requireNonNull(party, "Party cannot be null");
        Objects.requireNonNull(fee, "Fee cannot be null");
        Objects.requireNonNull(at, "Time cannot be null");
        if (!reason.isAllowedFor(party)) {
            throw new IllegalArgumentException("Party " + party + " cannot cancel with reason " + reason);
        }
        this.status = RideStatus.CANCELLED;
        this.cancellationReason = reason;
        this.cancelledBy = party;
        this.cancellationFee = fee;
        if (this.captain != null) {
            this.captain.releaseFromCancelledRide(at);
        }
        recordTimeline(at, RideStatus.CANCELLED,
                "Cancelled by " + party + " (" + reason + "), fee " + fee);
    }

    public void markRatedByCustomer() {
        this.ratedByCustomer = true;
    }

    public void markRatedByCaptain() {
        this.ratedByCaptain = true;
    }

    public List<TimelineEntry> getTimeline() {
        return Collections.unmodifiableList(timeline);
    }

    public String timelineAsText() {
        StringBuilder sb = new StringBuilder();
        sb.append("Timeline for ").append(id).append(":\n");
        for (TimelineEntry entry : timeline) {
            sb.append("  ").append(entry).append("\n");
        }
        return sb.toString();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Ride other)) return false;
        return Objects.equals(this.id, other.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return id + " [" + status.getLabel() + "] " + request.getPickup().getName()
                + " -> " + currentDrop.getName();
    }
}

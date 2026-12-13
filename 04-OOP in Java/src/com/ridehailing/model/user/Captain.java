package com.ridehailing.model.user;

import com.ridehailing.exception.CaptainBusyException;
import com.ridehailing.exception.CaptainNotEligibleException;
import com.ridehailing.model.common.Location;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.vehicle.Vehicle;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Captain (driver) user who owns a Vehicle (composition) and manages KYC, availability, and cash dues.
 */
public final class Captain extends User {
    private static int nextId = 2001;
    public static final Money CASH_DUES_LIMIT = Money.of(500);

    private final Vehicle vehicle;
    private CaptainStatus status;
    private final double maxPreferredTripKm;
    private Money duesOwed;
    private LocalDateTime freeSince;
    private String currentRideId;
    private int offersReceived;
    private int offersAccepted;

    public Captain(String name, String phone, Vehicle vehicle) {
        this(name, phone, vehicle, 60.0);
    }

    public Captain(String name, String phone, Vehicle vehicle, double maxPreferredTripKm) {
        this(name, phone, vehicle, maxPreferredTripKm, 0, 0, Money.ZERO);
    }

    public Captain(String name, String phone, Vehicle vehicle, double maxPreferredTripKm,
                   int pastRatingCount, int pastRatingTotal, Money openingDues) {
        super("CAP-" + (nextId++), name, phone, null, pastRatingCount, pastRatingTotal);
        this.vehicle = Objects.requireNonNull(vehicle, "Captain must have a vehicle");
        if (maxPreferredTripKm <= 0) {
            throw new IllegalArgumentException("Max preferred trip km must be positive");
        }
        this.maxPreferredTripKm = maxPreferredTripKm;
        this.duesOwed = Objects.requireNonNull(openingDues, "Opening dues cannot be null");
        this.status = CaptainStatus.KYC_PENDING;
    }

    @Override
    public String getRole() {
        return "Captain";
    }

    public Vehicle getVehicle() {
        return vehicle;
    }

    public CaptainStatus getStatus() {
        return status;
    }

    public double getMaxPreferredTripKm() {
        return maxPreferredTripKm;
    }

    public Money getDuesOwed() {
        return duesOwed;
    }

    public LocalDateTime getFreeSince() {
        return freeSince;
    }

    public String getCurrentRideId() {
        return currentRideId;
    }

    public void verifyKyc() {
        if (status != CaptainStatus.KYC_PENDING) {
            throw new IllegalStateException("KYC can only be verified when status is KYC_PENDING, current: " + status);
        }
        this.status = CaptainStatus.OFFLINE;
    }

    public void goOnline(Location location, LocalDateTime time) throws CaptainNotEligibleException {
        Objects.requireNonNull(location, "Location cannot be null");
        Objects.requireNonNull(time, "Time cannot be null");
        if (status != CaptainStatus.OFFLINE) {
            throw new CaptainNotEligibleException(
                    getId() + " (" + getName() + ") cannot go online from status " + status);
        }
        moveTo(location);
        this.freeSince = time;
        this.status = CaptainStatus.AVAILABLE;
    }

    public void goOffline() throws CaptainBusyException {
        if (status == CaptainStatus.ON_RIDE) {
            throw new CaptainBusyException(getId() + " cannot go offline while on ride " + currentRideId);
        }
        if (status == CaptainStatus.KYC_PENDING) {
            throw new IllegalStateException("Captain has not completed KYC yet");
        }
        this.status = CaptainStatus.OFFLINE;
    }

    public void recordOfferReceived() {
        this.offersReceived++;
    }

    public void acceptRide(String rideId, LocalDateTime at) throws CaptainBusyException {
        Objects.requireNonNull(rideId, "Ride ID cannot be null");
        Objects.requireNonNull(at, "Time cannot be null");
        if (status != CaptainStatus.AVAILABLE) {
            throw new CaptainBusyException(getId() + " is not available (status: " + status + ")");
        }
        this.offersAccepted++;
        this.currentRideId = rideId;
        this.status = CaptainStatus.ON_RIDE;
    }

    public void reachPickup(Location pickupLocation) {
        if (status != CaptainStatus.ON_RIDE) {
            throw new IllegalStateException("Captain must be ON_RIDE to reach pickup, current: " + status);
        }
        moveTo(pickupLocation);
    }

    public void updateEnRouteLocation(Location location) {
        if (status != CaptainStatus.ON_RIDE) {
            throw new IllegalStateException("Captain must be ON_RIDE to move en route");
        }
        moveTo(location);
    }

    public void finishRide(Location dropLocation, LocalDateTime at) {
        if (status != CaptainStatus.ON_RIDE) {
            throw new IllegalStateException("Captain must be ON_RIDE to finish ride, current: " + status);
        }
        moveTo(dropLocation);
        this.freeSince = Objects.requireNonNull(at, "Time cannot be null");
        this.currentRideId = null;
        this.status = CaptainStatus.AVAILABLE;
    }

    public void releaseFromCancelledRide(LocalDateTime at) {
        if (status == CaptainStatus.ON_RIDE) {
            this.freeSince = Objects.requireNonNull(at, "Time cannot be null");
            this.currentRideId = null;
            this.status = CaptainStatus.AVAILABLE;
        }
    }

    public boolean isBlockedForCash() {
        return duesOwed.isGreaterThan(CASH_DUES_LIMIT);
    }

    public void addDues(Money amount) {
        this.duesOwed = this.duesOwed.plus(amount);
    }

    public Money settleDues() {
        Money settled = this.duesOwed;
        this.duesOwed = Money.ZERO;
        return settled;
    }

    public boolean isFlagged() {
        return getRatingCount() >= 5 && getAverageRating() < 4.0;
    }

    public int getOffersReceived() {
        return offersReceived;
    }

    public int getOffersAccepted() {
        return offersAccepted;
    }

    public int getAcceptanceRatePercent() {
        if (offersReceived == 0) {
            return 100;
        }
        return (offersAccepted * 100) / offersReceived;
    }
}

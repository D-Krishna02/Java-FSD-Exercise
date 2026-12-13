package com.ridehailing.model.ride;

import com.ridehailing.model.common.Money;
import com.ridehailing.model.vehicle.VehicleType;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Immutable itemised fare receipt.
 * Computes waiting, surge, night charge, coupon discount, subtotal, GST, and total internally
 * so that line items can never disagree.
 */
public final class FareReceipt {
    public static final int GST_PERCENT = 5;
    public static final int NIGHT_SURCHARGE_PERCENT = 20;
    public static final long FREE_WAITING_MINUTES = 3;
    public static final Money WAITING_RATE_PER_MINUTE = Money.of(1);
    public static final Money FIRSTRIDE_DISCOUNT = Money.of(50);
    public static final Money FIRSTRIDE_MIN_TRIP_FARE = Money.of(100);

    private final String rideId;
    private final VehicleType vehicleType;
    private final double actualDistanceKm;
    private final long actualMinutes;
    private final long waitingMinutes;
    private final Money fareBeforeSurge;
    private final Money waitingCharge;
    private final BigDecimal surgeMultiplier;
    private final Money surgeCharge;
    private final boolean nightRide;
    private final Money nightCharge;
    private final Money tripFare;
    private final String couponCode;
    private final Money couponDiscount;
    private final List<OutstandingFee> previousFees;
    private final Money previousFeesTotal;
    private final Money subtotal;
    private final Money gst;
    private final Money total;

    public FareReceipt(String rideId,
                       VehicleType vehicleType,
                       double actualDistanceKm,
                       long actualMinutes,
                       long waitingMinutes,
                       Money fareBeforeSurge,
                       BigDecimal surgeMultiplier,
                       boolean nightRide,
                       String couponCode,
                       Money minimumVehicleFare,
                       List<OutstandingFee> previousFees) {
        this.rideId = Objects.requireNonNull(rideId, "Ride ID cannot be null");
        this.vehicleType = Objects.requireNonNull(vehicleType, "VehicleType cannot be null");
        this.actualDistanceKm = actualDistanceKm;
        this.actualMinutes = actualMinutes;
        this.waitingMinutes = Math.max(0L, waitingMinutes);
        this.fareBeforeSurge = Objects.requireNonNull(fareBeforeSurge, "Fare before surge cannot be null");
        this.surgeMultiplier = Objects.requireNonNull(surgeMultiplier, "Surge multiplier cannot be null");
        this.nightRide = nightRide;
        this.couponCode = (couponCode == null || couponCode.isBlank()) ? null : couponCode.trim().toUpperCase();
        Objects.requireNonNull(minimumVehicleFare, "Minimum vehicle fare cannot be null");

        long chargeableWait = Math.max(0L, this.waitingMinutes - FREE_WAITING_MINUTES);
        this.waitingCharge = WAITING_RATE_PER_MINUTE.times((double) chargeableWait);

        BigDecimal surgeDelta = this.surgeMultiplier.subtract(BigDecimal.ONE).max(BigDecimal.ZERO);
        this.surgeCharge = this.fareBeforeSurge.times(surgeDelta);

        this.nightCharge = nightRide
                ? this.fareBeforeSurge.plus(this.surgeCharge).percent(NIGHT_SURCHARGE_PERCENT)
                : Money.ZERO;

        this.tripFare = this.fareBeforeSurge
                .plus(this.waitingCharge)
                .plus(this.surgeCharge)
                .plus(this.nightCharge);

        Money discount = Money.ZERO;
        if ("FIRSTRIDE".equals(this.couponCode) && !this.tripFare.isLessThan(FIRSTRIDE_MIN_TRIP_FARE)) {
            Money maxAllowedDiscount = this.tripFare.isGreaterThan(minimumVehicleFare)
                    ? this.tripFare.minus(minimumVehicleFare)
                    : Money.ZERO;
            discount = FIRSTRIDE_DISCOUNT.min(maxAllowedDiscount);
        }
        this.couponDiscount = discount;

        this.previousFees = previousFees == null ? List.of() : List.copyOf(previousFees);
        Money prevTotal = Money.ZERO;
        for (OutstandingFee fee : this.previousFees) {
            prevTotal = prevTotal.plus(fee.getAmount());
        }
        this.previousFeesTotal = prevTotal;

        this.subtotal = this.tripFare.minus(this.couponDiscount).plus(this.previousFeesTotal);
        this.gst = this.subtotal.percent(GST_PERCENT);
        this.total = this.subtotal.plus(this.gst);
    }

    public String getRideId() { return rideId; }
    public VehicleType getVehicleType() { return vehicleType; }
    public double getActualDistanceKm() { return actualDistanceKm; }
    public long getActualMinutes() { return actualMinutes; }
    public long getWaitingMinutes() { return waitingMinutes; }
    public Money getFareBeforeSurge() { return fareBeforeSurge; }
    public Money getWaitingCharge() { return waitingCharge; }
    public BigDecimal getSurgeMultiplier() { return surgeMultiplier; }
    public Money getSurgeCharge() { return surgeCharge; }
    public boolean isNightRide() { return nightRide; }
    public Money getNightCharge() { return nightCharge; }
    public Money getTripFare() { return tripFare; }
    public String getCouponCode() { return couponCode; }
    public Money getCouponDiscount() { return couponDiscount; }
    public List<OutstandingFee> getPreviousFees() { return Collections.unmodifiableList(previousFees); }
    public Money getPreviousFeesTotal() { return previousFeesTotal; }
    public Money getSubtotal() { return subtotal; }
    public Money getGst() { return gst; }
    public Money getTotal() { return total; }

    /**
     * Ride amount net of coupon (before previous fees and GST) used for captain/platform split.
     */
    public Money getNetRideAmount() {
        return tripFare.minus(couponDiscount);
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append("=== FARE RECEIPT (").append(rideId).append(" - ").append(vehicleType.getDisplayName()).append(") ===\n");
        sb.append(String.format("  Distance / Time : %.2f km, %d min%n", actualDistanceKm, actualMinutes));
        sb.append(String.format("  Fare before surge: %s%n", fareBeforeSurge));
        if (!waitingCharge.isZero()) {
            sb.append(String.format("  Waiting (%d min) : %s%n", waitingMinutes, waitingCharge));
        }
        if (!surgeCharge.isZero()) {
            sb.append(String.format("  Surge (%sx)     : %s%n", surgeMultiplier, surgeCharge));
        }
        if (!nightCharge.isZero()) {
            sb.append(String.format("  Night charge 20%% : %s%n", nightCharge));
        }
        sb.append(String.format("  Trip fare        : %s%n", tripFare));
        if (!couponDiscount.isZero()) {
            sb.append(String.format("  Coupon (%s): -%s%n", couponCode, couponDiscount));
        }
        if (!previousFeesTotal.isZero()) {
            sb.append(String.format("  Previous fees    : %s%n", previousFeesTotal));
        }
        sb.append(String.format("  Subtotal         : %s%n", subtotal));
        sb.append(String.format("  GST (%d%%)         : %s%n", GST_PERCENT, gst));
        sb.append(String.format("  TOTAL            : %s", total));
        return sb.toString();
    }
}

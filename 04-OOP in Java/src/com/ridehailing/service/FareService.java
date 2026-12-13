package com.ridehailing.service;

import com.ridehailing.model.common.Location;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.common.ServiceArea;
import com.ridehailing.model.ride.FareEstimate;
import com.ridehailing.model.ride.FareReceipt;
import com.ridehailing.model.ride.OutstandingFee;
import com.ridehailing.model.ride.Ride;
import com.ridehailing.model.vehicle.Auto;
import com.ridehailing.model.vehicle.Bike;
import com.ridehailing.model.vehicle.CabEconomy;
import com.ridehailing.model.vehicle.CabPremium;
import com.ridehailing.model.vehicle.Vehicle;
import com.ridehailing.model.vehicle.VehicleType;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Computes surge multipliers, pre-ride fare estimates, and final itemised FareReceipts.
 */
public final class FareService {
    private static final BigDecimal MAX_SURGE = new BigDecimal("2.0");

    private final Map<VehicleType, Vehicle> rateCards = new EnumMap<>(VehicleType.class);

    public FareService() {
        rateCards.put(VehicleType.BIKE, new Bike("TN-01-AA-0001", "Reference Bike"));
        rateCards.put(VehicleType.AUTO, new Auto("TN-01-AA-0002", "Reference Auto"));
        rateCards.put(VehicleType.CAB_ECONOMY, new CabEconomy("TN-01-AA-0003", "Reference Economy"));
        rateCards.put(VehicleType.CAB_PREMIUM, new CabPremium("TN-01-AA-0004", "Reference Premium"));
    }

    public Vehicle prototypeFor(VehicleType type) {
        return rateCards.get(type);
    }

    public BigDecimal calculateSurge(boolean peakHour, boolean hotspot,
                                     int openRequestsNearPickup, int freeCaptainsNearPickup) {
        double surge = 1.0;
        if (peakHour) {
            surge += 0.1;
            if (hotspot) {
                surge += 0.3;
            }
        }
        int demand = openRequestsNearPickup + 1;
        int supply = freeCaptainsNearPickup;
        if (supply == 0) {
            surge += 0.5;
        } else if (demand > supply) {
            surge += 0.25 * (demand - supply) / supply;
        }
        BigDecimal rounded = BigDecimal.valueOf(surge).setScale(1, RoundingMode.HALF_UP);
        return rounded.min(MAX_SURGE);
    }

    public FareEstimate estimateFare(VehicleType type, Location pickup, Location drop,
                                     LocalDateTime time, int openRequestsNearPickup, int freeCaptainsNearPickup) {
        Vehicle v = prototypeFor(type);
        double distanceKm = pickup.distanceTo(drop);
        boolean peakHour = ServiceArea.isPeakHour(time);
        boolean hotspot = ServiceArea.isHotspot(pickup);
        boolean congested = ServiceArea.isCongestedZone(pickup) || ServiceArea.isCongestedZone(drop);

        long minutes = v.travelMinutes(distanceKm, peakHour, congested);
        BigDecimal surge = calculateSurge(peakHour, hotspot, openRequestsNearPickup, freeCaptainsNearPickup);
        Money baseFare = v.calculateBaseFare(distanceKm, minutes);
        Money surgeCharge = baseFare.times(surge.subtract(BigDecimal.ONE).max(BigDecimal.ZERO));
        Money nightCharge = ServiceArea.isNightHour(time)
                ? baseFare.plus(surgeCharge).percent(FareReceipt.NIGHT_SURCHARGE_PERCENT)
                : Money.ZERO;
        Money subtotal = baseFare.plus(surgeCharge).plus(nightCharge);
        Money total = subtotal.plus(subtotal.percent(FareReceipt.GST_PERCENT));
        return new FareEstimate(type, distanceKm, minutes, surge, total);
    }

    public List<FareEstimate> estimateAll(Location pickup, Location drop, LocalDateTime time,
                                          int openRequestsNearPickup, Map<VehicleType, Integer> freeCaptainsByType) {
        List<FareEstimate> estimates = new ArrayList<>();
        for (VehicleType type : VehicleType.values()) {
            int supply = freeCaptainsByType.getOrDefault(type, 0);
            estimates.add(estimateFare(type, pickup, drop, time, openRequestsNearPickup, supply));
        }
        return estimates;
    }

    public FareReceipt buildReceipt(Ride ride, Vehicle vehicle, List<OutstandingFee> previousFees) {
        double distanceKm = ride.actualDistanceKm();
        long minutes = ride.actualDurationMinutes();
        Money fareBeforeSurge = vehicle.calculateBaseFare(distanceKm, minutes);
        boolean nightRide = ServiceArea.isNightHour(ride.getStartedAt());
        return new FareReceipt(
                ride.getId(),
                vehicle.getType(),
                distanceKm,
                minutes,
                ride.getWaitingMinutes(),
                fareBeforeSurge,
                ride.getLockedSurge(),
                nightRide,
                ride.getRequest().getCouponCode(),
                vehicle.minimumFare(),
                previousFees
        );
    }
}

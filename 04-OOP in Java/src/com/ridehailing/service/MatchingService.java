package com.ridehailing.service;

import com.ridehailing.exception.CaptainBusyException;
import com.ridehailing.exception.InvalidRideStatusException;
import com.ridehailing.exception.NoCaptainAvailableException;
import com.ridehailing.model.common.Location;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.common.ServiceArea;
import com.ridehailing.model.payment.PaymentMethod;
import com.ridehailing.model.ride.CancellationReason;
import com.ridehailing.model.ride.Ride;
import com.ridehailing.model.user.Captain;
import com.ridehailing.model.user.CaptainStatus;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Matches rides to the nearest eligible captains, enforcing all 6 eligibility rules
 * and a maximum of 3 rejections.
 */
public final class MatchingService {
    public static final double MATCH_RADIUS_KM = 7.5;
    public static final int MAX_REJECTIONS = 3;

    private final CaptainService captainService;
    private final List<String> lastOfferLog = new ArrayList<>();

    public MatchingService(CaptainService captainService) {
        this.captainService = Objects.requireNonNull(captainService, "CaptainService cannot be null");
    }

    public List<String> getLastOfferLog() {
        return List.copyOf(lastOfferLog);
    }

    /**
     * Returns null if eligible, or a human-readable ineligibility reason otherwise.
     */
    public String ineligibilityReason(Captain captain, Ride ride, LocalDateTime now) {
        if (captain.getStatus() == CaptainStatus.KYC_PENDING) {
            return "KYC pending";
        }
        if (captain.getStatus() == CaptainStatus.OFFLINE) {
            return "offline";
        }
        if (!captain.getStatus().canReceiveOffers()) {
            return "busy (" + captain.getStatus().getLabel() + ")";
        }
        if (captain.getFreeSince() == null || captain.getFreeSince().isAfter(now)) {
            return "not free yet (free at " + captain.getFreeSince() + ")";
        }
        if (captain.getVehicle().getType() != ride.getRequest().getVehicleType()) {
            return "wrong vehicle (" + captain.getVehicle().getType().getDisplayName() + ")";
        }
        Location pickup = ride.getRequest().getPickup();
        double dist = captain.getLocation().distanceTo(pickup);
        if (dist > MATCH_RADIUS_KM) {
            return String.format("too far (%.1f km at %s)", dist, captain.getLocation().getName());
        }
        if (ride.getRequest().getPaymentMethod() == PaymentMethod.CASH && captain.isBlockedForCash()) {
            return "blocked for cash rides (owes " + captain.getDuesOwed() + ")";
        }
        if (ride.isCaptainExcluded(captain)) {
            return "already rejected or cancelled this ride";
        }
        return null;
    }

    public int countFreeCaptainsNear(Location pickup, com.ridehailing.model.vehicle.VehicleType type, LocalDateTime now) {
        int count = 0;
        for (Captain c : captainService.allCaptains()) {
            if (c.getStatus().canReceiveOffers()
                    && c.getFreeSince() != null && !c.getFreeSince().isAfter(now)
                    && c.getVehicle().getType() == type
                    && c.getLocation() != null
                    && c.getLocation().isWithinKm(pickup, MATCH_RADIUS_KM)) {
                count++;
            }
        }
        return count;
    }

    public Captain dispatch(Ride ride, LocalDateTime now)
            throws NoCaptainAvailableException, InvalidRideStatusException {
        lastOfferLog.clear();
        Location pickup = ride.getRequest().getPickup();

        List<Captain> eligible = new ArrayList<>();
        for (Captain captain : captainService.allCaptains()) {
            String reason = ineligibilityReason(captain, ride, now);
            if (reason == null) {
                eligible.add(captain);
            } else {
                lastOfferLog.add("SKIP " + captain.getId() + " (" + captain.getName() + "): " + reason);
            }
        }

        eligible.sort(Comparator
                .comparingDouble((Captain c) -> c.getLocation().distanceTo(pickup))
                .thenComparing(Captain::getId));

        int rejections = 0;
        double tripDistanceKm = ride.getFareEstimate().getDistanceKm();

        for (Captain candidate : eligible) {
            candidate.recordOfferReceived();
            double distToPickup = candidate.getLocation().distanceTo(pickup);
            if (tripDistanceKm > candidate.getMaxPreferredTripKm()) {
                rejections++;
                ride.addExcludedCaptain(candidate);
                lastOfferLog.add(String.format("OFFER %s (%s, %.2f km away) -> REJECTED (trip %.1f km > max %.1f km)",
                        candidate.getId(), candidate.getName(), distToPickup,
                        tripDistanceKm, candidate.getMaxPreferredTripKm()));
                if (rejections >= MAX_REJECTIONS) {
                    ride.cancel(CancellationReason.NO_CAPTAIN_AVAILABLE,
                            CancellationReason.Party.SYSTEM, Money.ZERO, now);
                    throw new NoCaptainAvailableException(
                            "No captain available for " + ride.getId() + " after " + rejections + " rejections");
                }
                continue;
            }

            try {
                candidate.acceptRide(ride.getId(), now);
                boolean peak = ServiceArea.isPeakHour(now);
                boolean congested = ServiceArea.isCongestedZone(candidate.getLocation())
                        || ServiceArea.isCongestedZone(pickup);
                long etaMinutes = candidate.getVehicle().travelMinutes(distToPickup, peak, congested);
                LocalDateTime eta = now.plusMinutes(etaMinutes);
                ride.assignCaptain(candidate, now, eta);
                lastOfferLog.add(String.format("OFFER %s (%s, %.2f km away) -> ACCEPTED (ETA %d min)",
                        candidate.getId(), candidate.getName(), distToPickup, etaMinutes));
                return candidate;
            } catch (CaptainBusyException e) {
                lastOfferLog.add("OFFER " + candidate.getId() + " -> FAILED (" + e.getMessage() + ")");
            }
        }

        ride.cancel(CancellationReason.NO_CAPTAIN_AVAILABLE,
                CancellationReason.Party.SYSTEM, Money.ZERO, now);
        throw new NoCaptainAvailableException("No eligible captain available for " + ride.getId());
    }
}

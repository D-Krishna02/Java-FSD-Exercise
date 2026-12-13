package com.ridehailing.service;

import com.ridehailing.exception.InvalidRideStatusException;
import com.ridehailing.model.ride.Ride;
import com.ridehailing.model.ride.RideStatus;
import com.ridehailing.model.user.Captain;
import com.ridehailing.model.user.Customer;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Manages two-sided ratings, captain leaderboard, and flagged captains.
 */
public final class RatingService {
    private final CaptainService captainService;

    public RatingService(CaptainService captainService) {
        this.captainService = Objects.requireNonNull(captainService, "CaptainService cannot be null");
    }

    public void rateCaptain(Ride ride, Customer customer, int stars) throws InvalidRideStatusException {
        Objects.requireNonNull(ride, "Ride cannot be null");
        if (ride.getStatus() != RideStatus.COMPLETED) {
            throw new InvalidRideStatusException("Only COMPLETED rides can be rated, current: " + ride.getStatus());
        }
        if (!ride.getRequest().getCustomer().equals(customer)) {
            throw new IllegalArgumentException("Only the ride's customer can rate the captain");
        }
        if (ride.isRatedByCustomer()) {
            throw new IllegalStateException("Customer has already rated ride " + ride.getId());
        }
        ride.getCaptain().receiveRating(stars);
        ride.markRatedByCustomer();
    }

    public void rateCustomer(Ride ride, Captain captain, int stars) throws InvalidRideStatusException {
        Objects.requireNonNull(ride, "Ride cannot be null");
        if (ride.getStatus() != RideStatus.COMPLETED) {
            throw new InvalidRideStatusException("Only COMPLETED rides can be rated, current: " + ride.getStatus());
        }
        if (!captain.equals(ride.getCaptain())) {
            throw new IllegalArgumentException("Only the ride's captain can rate the customer");
        }
        if (ride.isRatedByCaptain()) {
            throw new IllegalStateException("Captain has already rated ride " + ride.getId());
        }
        ride.getRequest().getCustomer().receiveRating(stars);
        ride.markRatedByCaptain();
    }

    public List<Captain> leaderboard() {
        List<Captain> sorted = new ArrayList<>(captainService.allCaptains());
        Comparator<Captain> byRatingDescThenCountDesc = new Comparator<>() {
            @Override
            public int compare(Captain a, Captain b) {
                int cmp = Double.compare(b.getAverageRating(), a.getAverageRating());
                if (cmp != 0) return cmp;
                cmp = Integer.compare(b.getRatingCount(), a.getRatingCount());
                if (cmp != 0) return cmp;
                return a.getId().compareTo(b.getId());
            }
        };
        sorted.sort(byRatingDescThenCountDesc);
        return sorted;
    }

    public List<Captain> flaggedCaptains() {
        List<Captain> flagged = new ArrayList<>();
        for (Captain c : captainService.allCaptains()) {
            if (c.isFlagged()) {
                flagged.add(c);
            }
        }
        return flagged;
    }
}

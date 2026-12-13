package com.ridehailing.model.ride;

import com.ridehailing.model.common.Money;
import com.ridehailing.model.user.Captain;

import java.util.Objects;

/**
 * Immutable record of an unpaid cancellation or no-show fee owed to a specific captain.
 */
public final class OutstandingFee {
    private final String sourceRideId;
    private final Captain owedToCaptain;
    private final Money amount;
    private final CancellationReason reason;

    public OutstandingFee(String sourceRideId, Captain owedToCaptain, Money amount, CancellationReason reason) {
        this.sourceRideId = Objects.requireNonNull(sourceRideId, "Source ride ID cannot be null");
        this.owedToCaptain = Objects.requireNonNull(owedToCaptain, "Captain cannot be null");
        this.amount = Objects.requireNonNull(amount, "Amount cannot be null");
        this.reason = Objects.requireNonNull(reason, "Reason cannot be null");
    }

    public String getSourceRideId() {
        return sourceRideId;
    }

    public Captain getOwedToCaptain() {
        return owedToCaptain;
    }

    public Money getAmount() {
        return amount;
    }

    public CancellationReason getReason() {
        return reason;
    }

    @Override
    public String toString() {
        return amount + " (" + reason + " from " + sourceRideId + " -> " + owedToCaptain.getName() + ")";
    }
}

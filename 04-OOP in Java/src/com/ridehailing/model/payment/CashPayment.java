package com.ridehailing.model.payment;

import com.ridehailing.model.common.Money;
import com.ridehailing.model.user.Captain;

import java.util.Objects;

public final class CashPayment implements Payable {
    private final Captain captain;
    private PaymentStatus status = PaymentStatus.NOT_ATTEMPTED;
    private String message = "Payment not attempted";

    public CashPayment(Captain captain) {
        this.captain = Objects.requireNonNull(captain, "Captain cannot be null");
    }

    /**
     * Narrows throws clause: CashPayment never throws a checked RideHailingException.
     */
    @Override
    public PaymentStatus pay(Money amount) {
        Objects.requireNonNull(amount, "Amount cannot be null");
        if (status != PaymentStatus.NOT_ATTEMPTED) {
            throw new IllegalStateException("Payment object can only be used once");
        }
        this.status = PaymentStatus.SUCCESS;
        this.message = "Cash " + amount + " collected by " + captain.getName() + " (" + captain.getId() + ")";
        return status;
    }

    @Override
    public PaymentMethod method() {
        return PaymentMethod.CASH;
    }

    @Override
    public PaymentStatus status() {
        return status;
    }

    @Override
    public String resultMessage() {
        return message;
    }
}

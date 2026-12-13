package com.ridehailing.model.payment;

import com.ridehailing.model.common.Money;

import java.util.Objects;
import java.util.Random;

public final class UpiPayment implements Payable {
    private final String upiId;
    private final boolean bankInOutage;
    private final Random random;
    private PaymentStatus status = PaymentStatus.NOT_ATTEMPTED;
    private String message = "Payment not attempted";
    private String referenceId;

    public UpiPayment(String upiId, boolean bankInOutage, Random random) {
        if (upiId == null || !upiId.contains("@")) {
            throw new IllegalArgumentException("Invalid UPI ID: " + upiId);
        }
        this.upiId = upiId;
        this.bankInOutage = bankInOutage;
        this.random = Objects.requireNonNull(random, "Random cannot be null");
    }

    /**
     * Narrows throws clause: UpiPayment reports bank outage via PaymentStatus.FAILED.
     */
    @Override
    public PaymentStatus pay(Money amount) {
        Objects.requireNonNull(amount, "Amount cannot be null");
        if (status != PaymentStatus.NOT_ATTEMPTED) {
            throw new IllegalStateException("Payment object can only be used once");
        }
        if (bankInOutage) {
            this.status = PaymentStatus.FAILED;
            this.message = "UPI payment of " + amount + " from " + upiId + " failed: bank server outage";
            return status;
        }
        long refNum = 100_000_000_000L + (Math.abs(random.nextLong()) % 900_000_000_000L);
        this.referenceId = String.valueOf(refNum);
        this.status = PaymentStatus.SUCCESS;
        this.message = "UPI payment of " + amount + " from " + upiId + " succeeded (Ref: " + referenceId + ")";
        return status;
    }

    public String getReferenceId() {
        return referenceId;
    }

    @Override
    public PaymentMethod method() {
        return PaymentMethod.UPI;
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

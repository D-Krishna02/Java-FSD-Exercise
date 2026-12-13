package com.ridehailing.model.payment;

import com.ridehailing.exception.InsufficientWalletBalanceException;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.user.Customer;

import java.util.Objects;

public final class WalletPayment implements Payable {
    private final Customer customer;
    private PaymentStatus status = PaymentStatus.NOT_ATTEMPTED;
    private String message = "Payment not attempted";

    public WalletPayment(Customer customer) {
        this.customer = Objects.requireNonNull(customer, "Customer cannot be null");
    }

    /**
     * Narrows throws clause to InsufficientWalletBalanceException.
     */
    @Override
    public PaymentStatus pay(Money amount) throws InsufficientWalletBalanceException {
        Objects.requireNonNull(amount, "Amount cannot be null");
        if (status != PaymentStatus.NOT_ATTEMPTED) {
            throw new IllegalStateException("Payment object can only be used once");
        }
        try {
            customer.debitWallet(amount);
            this.status = PaymentStatus.SUCCESS;
            this.message = "Wallet debited " + amount + " (remaining: " + customer.getWalletBalance() + ")";
            return status;
        } catch (InsufficientWalletBalanceException ex) {
            this.status = PaymentStatus.FAILED;
            this.message = ex.getMessage();
            throw ex;
        }
    }

    @Override
    public PaymentMethod method() {
        return PaymentMethod.WALLET;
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

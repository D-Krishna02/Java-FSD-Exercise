package com.ridehailing.service;

import com.ridehailing.exception.RideHailingException;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.payment.CashPayment;
import com.ridehailing.model.payment.Payable;
import com.ridehailing.model.payment.PaymentMethod;
import com.ridehailing.model.payment.PaymentStatus;
import com.ridehailing.model.payment.UpiPayment;
import com.ridehailing.model.payment.WalletPayment;
import com.ridehailing.model.ride.Ride;
import com.ridehailing.model.user.Captain;
import com.ridehailing.model.user.Customer;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Objects;
import java.util.Random;
import java.util.Set;

/**
 * Processes payments polymorphically via Payable.pay(amount) without ever using instanceof.
 */
public final class PaymentService {
    private final Random random;
    private final Set<String> banksInOutage = new HashSet<>();

    public PaymentService(Random random) {
        this.random = Objects.requireNonNull(random, "Random cannot be null");
    }

    public void setBankOutage(String bankHandle, boolean inOutage) {
        String key = bankHandle.trim().toLowerCase();
        if (inOutage) {
            banksInOutage.add(key);
        } else {
            banksInOutage.remove(key);
        }
    }

    public boolean isBankInOutage(String upiId) {
        int atIdx = upiId.indexOf('@');
        if (atIdx < 0) {
            return false;
        }
        String bank = upiId.substring(atIdx + 1).trim().toLowerCase();
        return banksInOutage.contains(bank);
    }

    public Payable createPayable(PaymentMethod method, Customer customer, Captain captain) {
        return switch (method) {
            case CASH -> new CashPayment(captain);
            case WALLET -> new WalletPayment(customer);
            case UPI -> new UpiPayment(customer.getUpiId(), isBankInOutage(customer.getUpiId()), random);
        };
    }

    /**
     * Dynamic dispatch: calls payable.pay(amount) without knowing the concrete Payable class.
     */
    public PaymentStatus processPayment(Ride ride, Payable payable, EarningsService earningsService, LocalDateTime at)
            throws RideHailingException {
        Objects.requireNonNull(ride, "Ride cannot be null");
        Objects.requireNonNull(payable, "Payable cannot be null");
        Objects.requireNonNull(earningsService, "EarningsService cannot be null");

        Money amount = ride.getReceipt().getTotal();
        try {
            PaymentStatus result = payable.pay(amount);
            if (result == PaymentStatus.SUCCESS) {
                ride.complete(payable.method(), at);
                earningsService.recordRidePayment(ride, payable.method(), at);
                return PaymentStatus.SUCCESS;
            }
            ride.markPaymentPending(payable.resultMessage(), at);
            return PaymentStatus.FAILED;
        } catch (RideHailingException ex) {
            ride.markPaymentPending(ex.getMessage(), at);
            throw ex;
        }
    }
}

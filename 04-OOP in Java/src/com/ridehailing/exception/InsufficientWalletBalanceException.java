package com.ridehailing.exception;

import com.ridehailing.model.common.Money;

public class InsufficientWalletBalanceException extends RideHailingException {
    private final Money balance;
    private final Money required;

    public InsufficientWalletBalanceException(String message, Money balance, Money required) {
        super(message);
        this.balance = balance;
        this.required = required;
    }

    public Money getBalance() {
        return balance;
    }

    public Money getRequired() {
        return required;
    }
}

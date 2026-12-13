package com.ridehailing.model.payment;

public enum PaymentMethod {
    UPI("UPI"),
    CASH("Cash"),
    WALLET("Wallet");

    private final String label;

    PaymentMethod(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}

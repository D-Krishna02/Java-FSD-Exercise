package com.ridehailing.model.payment;

public enum PaymentStatus {
    NOT_ATTEMPTED("Not Attempted"),
    SUCCESS("Success"),
    FAILED("Failed");

    private final String label;

    PaymentStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}

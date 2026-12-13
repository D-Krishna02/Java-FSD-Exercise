package com.ridehailing.model.ride;

public enum CancellationReason {
    CUSTOMER_CHANGED_PLANS(Party.CUSTOMER),
    CUSTOMER_NO_SHOW(Party.CAPTAIN),
    OTP_FAILED(Party.SYSTEM),
    NO_CAPTAIN_AVAILABLE(Party.SYSTEM);

    public enum Party {
        CUSTOMER,
        CAPTAIN,
        SYSTEM
    }

    private final Party allowedParty;

    CancellationReason(Party allowedParty) {
        this.allowedParty = allowedParty;
    }

    public Party getAllowedParty() {
        return allowedParty;
    }

    public boolean isAllowedFor(Party party) {
        return this.allowedParty == party;
    }
}

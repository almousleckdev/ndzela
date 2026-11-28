package com.ndzela.admin.freecharging.domain;

public enum EligibilityReason {
    ELIGIBLE,
    NO_AGREEMENT,
    AGREEMENT_SUSPENDED,
    AGREEMENT_NOT_STARTED,
    AGREEMENT_ENDED,
    OUTSIDE_WINDOW,
    UNPAID_DAYS,
    RENT_TO_PAY,
    DRIVER_SUSPENDED,
    NO_ACTIVE_CONTRACT,
    NOT_LINKED
}

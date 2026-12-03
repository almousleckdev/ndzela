package com.ndzela.admin.contract.application;

import java.time.LocalDate;
import java.time.Period;

// Mali moto's two end states: a 6-consecutive-unpaid-day rupture, and ownership transfer once 18
// unbroken calendar months of payment have elapsed.
public final class OwnershipTransferEvaluator {
    private static final int RUPTURE_UNPAID_DAYS = 6;
    private static final int TRANSFER_MONTHS = 18;

    private OwnershipTransferEvaluator() {}

    public static boolean ruptured(int consecutiveUnpaid) {
        return consecutiveUnpaid >= RUPTURE_UNPAID_DAYS;
    }

    public static boolean eligible(LocalDate streakStartedAt, LocalDate today) {
        return Period.between(streakStartedAt, today).toTotalMonths() >= TRANSFER_MONTHS;
    }
}

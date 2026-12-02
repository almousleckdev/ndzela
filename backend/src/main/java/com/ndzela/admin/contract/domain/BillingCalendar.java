package com.ndzela.admin.contract.domain;

import java.time.DayOfWeek;
import java.time.LocalDate;

public final class BillingCalendar {
    public static final int CONTRACT_DAYS = 1248;

    private BillingCalendar() {}

    // The rent days (every day but Sunday) up to and including `endInclusive`, from `start` itself when `startInclusive`, otherwise from the day after it.
    public static int billableDaysBetween(LocalDate start, LocalDate endInclusive, boolean startInclusive) {
        int counted = 0;
        for (LocalDate day = startInclusive ? start : start.plusDays(1); !day.isAfter(endInclusive); day = day.plusDays(1)) {
            if (day.getDayOfWeek() != DayOfWeek.SUNDAY) {
                counted++;
            }
        }
        return counted;
    }

    public static LocalDate endDate(LocalDate start, int billableDays, boolean startInclusive) {
        LocalDate day = startInclusive ? start.minusDays(1) : start;
        int counted = 0;
        while (counted < billableDays) {
            day = day.plusDays(1);
            if (day.getDayOfWeek() != DayOfWeek.SUNDAY) {
                counted++;
            }
        }
        return day;
    }
}

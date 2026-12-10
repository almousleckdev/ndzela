package com.ndzela.admin.contract.api.dto;

import com.ndzela.admin.common.exception.BusinessRuleViolationException;
import com.ndzela.admin.contract.domain.BillingCalendar;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;

// The financial terms of a contract before it exists
public record ContractTerms(LocalDate startDate, LocalDate endDate, int billableDays, BigDecimal dailyRent, BigDecimal deposit, BigDecimal totalPrice) {
    // The standard 1 248 billable days from the start (not billing the start day itself); the deposit must be a positive whole amount.
    public static ContractTerms of(LocalDate start, BigDecimal dailyRent, BigDecimal deposit) {
        return of(start, dailyRent, deposit, false, false);
    }

    // `startDayBillable`: the start day itself counts as day 1 (new contracts only, ADR-0052). `startDayHalf`: that start day is a half day (signed from noon on).
    public static ContractTerms of(LocalDate start, BigDecimal dailyRent, BigDecimal deposit, boolean startDayBillable, boolean startDayHalf) {
        return of(start, dailyRent, deposit, startDayBillable, startDayHalf, 0);
    }

    // `usedDays`: a previously-used vehicle's already-elapsed billable days, carried over onto this
    // contract so it needs that many fewer days to complete (never below 1; never more than the
    // standard day count is shortened by).
    public static ContractTerms of(LocalDate start, BigDecimal dailyRent, BigDecimal deposit, boolean startDayBillable, boolean startDayHalf, int usedDays) {
        if (deposit == null || deposit.signum() <= 0 || deposit.stripTrailingZeros().scale() > 0) {
            throw new BusinessRuleViolationException("DEPOSIT_INVALID", "The deposit must be a positive whole amount.");
        }
        BigDecimal rent = dailyRent.setScale(0, RoundingMode.HALF_UP);
        int days = Math.max(1, BillingCalendar.CONTRACT_DAYS - Math.min(usedDays, BillingCalendar.CONTRACT_DAYS));
        BigDecimal full = rent.multiply(BigDecimal.valueOf(days));
        BigDecimal total = startDayBillable && startDayHalf ? full.subtract(rent.divide(BigDecimal.valueOf(2), 0, RoundingMode.HALF_UP)) : full;
        return new ContractTerms(start, BillingCalendar.endDate(start, days, startDayBillable), days, rent, deposit.setScale(0), total);
    }

    // No fixed end, day count or total price (Mali's car/moto contracts, tacitly renewed day to day); the
    // deposit is the server-fixed amount for the kind, never the staff-entered one.
    public static ContractTerms openEnded(LocalDate start, BigDecimal dailyRent, BigDecimal fixedDeposit) {
        return new ContractTerms(start, null, 0, dailyRent.setScale(0, RoundingMode.HALF_UP), fixedDeposit.setScale(0), null);
    }
}

package com.ndzela.admin.contract.api.dto;

import com.ndzela.admin.contract.domain.BillingCalendar;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class ContractTermsTest {

    @Test
    void zeroUsedDaysGivesTheStandardTwelveHundredAndFortyEightDays() {
        LocalDate start = LocalDate.of(2026, 1, 1);
        BigDecimal rent = new BigDecimal("23000");
        ContractTerms withUsedDays = ContractTerms.of(start, rent, new BigDecimal("250000"), true, false, 0);
        ContractTerms withoutUsedDays = ContractTerms.of(start, rent, new BigDecimal("250000"), true, false);

        assertEquals(1248, withUsedDays.billableDays());
        assertEquals(withoutUsedDays.endDate(), withUsedDays.endDate());
        assertEquals(withoutUsedDays.totalPrice(), withUsedDays.totalPrice());
    }

    @Test
    void shortensDaysEndDateAndTotalPriceByTheUsedAmount() {
        LocalDate start = LocalDate.of(2026, 1, 1);
        BigDecimal rent = new BigDecimal("23000");
        ContractTerms terms = ContractTerms.of(start, rent, new BigDecimal("250000"), true, false, 200);

        assertEquals(1048, terms.billableDays());
        assertEquals(rent.multiply(BigDecimal.valueOf(1048)), terms.totalPrice());
        assertEquals(BillingCalendar.endDate(start, 1048, true), terms.endDate());
    }

    @Test
    void flooredAtOneDayWhenUsedDaysReachesOrExceedsTwelveHundredAndFortyEight() {
        LocalDate start = LocalDate.of(2026, 1, 1);
        BigDecimal rent = new BigDecimal("23000");

        assertEquals(1, ContractTerms.of(start, rent, new BigDecimal("250000"), true, false, 1248).billableDays());
        assertEquals(1, ContractTerms.of(start, rent, new BigDecimal("250000"), true, false, 1300).billableDays());
    }

    @Test
    void openEndedTermsHaveNoEndDateNoBillableDaysAndNoTotalPrice() {
        ContractTerms terms = ContractTerms.openEnded(LocalDate.of(2026, 1, 1), new BigDecimal("20000"), BigDecimal.ZERO);
        assertNull(terms.endDate());
        assertEquals(0, terms.billableDays());
        assertEquals(BigDecimal.ZERO, terms.deposit());
        assertNull(terms.totalPrice());
    }

    @Test
    void openEndedTermsKeepTheServerFixedDepositVerbatim() {
        ContractTerms terms = ContractTerms.openEnded(LocalDate.of(2026, 1, 1), new BigDecimal("3950"), new BigDecimal(23700));
        assertEquals(new BigDecimal(23700), terms.deposit());
    }
}

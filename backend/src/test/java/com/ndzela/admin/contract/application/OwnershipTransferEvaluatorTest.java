package com.ndzela.admin.contract.application;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

// Mali moto's two end states: rupture at 6 consecutive unpaid days, ownership transfer after 18
// unbroken months.
class OwnershipTransferEvaluatorTest {
    @Test
    void rupturesOnlyAtSixConsecutiveUnpaidDaysOrMore() {
        assertFalse(OwnershipTransferEvaluator.ruptured(5));
        assertTrue(OwnershipTransferEvaluator.ruptured(6));
        assertTrue(OwnershipTransferEvaluator.ruptured(7));
    }

    @Test
    void eligibleOnlyOnceEighteenCalendarMonthsHaveElapsed() {
        assertFalse(OwnershipTransferEvaluator.eligible(LocalDate.of(2026, 1, 15), LocalDate.of(2027, 7, 14)));
        assertTrue(OwnershipTransferEvaluator.eligible(LocalDate.of(2026, 1, 15), LocalDate.of(2027, 7, 15)));
    }
}

package com.ndzela.admin.payment;

import com.ndzela.admin.payment.application.AccountCalculator;
import com.ndzela.admin.payment.application.model.AccountInput;
import com.ndzela.admin.payment.application.model.AccountState;
import com.ndzela.admin.payment.domain.DeadlineRule;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

// ADR-0059: a rent correction is forward-only. A day due before the changeover keeps pricing at the old
// rent; a day due on or after it uses the corrected one. Neither day's status (paid/unpaid) is at stake
// here - only the amount charged, which is what a corrected rent must never alter for the past.
class AccountCalculatorRentCorrectionTest {
    private static final ZoneId ZONE = ZoneId.of("Africa/Libreville");
    private static final LocalDate START = LocalDate.of(2026, 9, 30);
    private static final LocalDate CHANGEOVER = LocalDate.of(2026, 10, 10);

    private static Instant at(String local) {
        return LocalDateTime.parse(local).atZone(ZONE).toInstant();
    }

    private static AccountState stateAt(String now) {
        return AccountCalculator.compute(new AccountInput(START, START.plusDays(2000), null, new BigDecimal("23000"), List.of(), List.of(), List.of(), ZONE, at(now),
                Set.<LocalDate>of(), java.util.Map.<LocalDate, LocalDate>of(), (OffsetDateTime) null, false, DeadlineRule.GABON, new BigDecimal("10"), CHANGEOVER));
    }

    @Test
    void aDayBeforeTheChangeoverKeepsTheOldRent() {
        AccountState state = stateAt("2026-10-05T08:00:00");

        assertEquals(new BigDecimal("10"), state.days().get(0).amount());
    }

    @Test
    void aDayOnOrAfterTheChangeoverUsesTheCorrectedRent() {
        AccountState state = stateAt("2026-10-12T08:00:00");

        var changeoverDay = state.days().stream().filter(d -> d.day().equals(CHANGEOVER)).findFirst().orElseThrow();

        assertEquals(new BigDecimal("23000"), changeoverDay.amount());
    }
}

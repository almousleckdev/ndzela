package com.ndzela.admin.payment.application;

import com.ndzela.admin.payment.domain.DeadlineRule;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.assertEquals;

// The deadline for a day's rent: noon the next day for Gabon (today's own behaviour, now explicit), and
// the Mali rule each contract kind fixes for itself.
class AccountCalculatorTest {
    private static final ZoneId ZONE = ZoneId.of("Africa/Libreville");
    private static final LocalDate DAY = LocalDate.of(2026, 10, 5);

    private static long instant(String local) {
        return LocalDateTime.parse(local).atZone(ZONE).toInstant().toEpochMilli();
    }

    @Test
    void gabonsDeadlineIsNoonTheNextDay() {
        assertEquals(instant("2026-10-06T12:00:00"), AccountCalculator.dueAt(DAY, ZONE, DeadlineRule.GABON).toEpochMilli());
    }

    @Test
    void maliMotosDeadlineIsNineAmTheNextDay() {
        assertEquals(instant("2026-10-06T09:00:00"), AccountCalculator.dueAt(DAY, ZONE, DeadlineRule.MALI_MOTO).toEpochMilli());
    }

    @Test
    void maliCarsDeadlineIsMidnightTheNextDay() {
        assertEquals(instant("2026-10-06T00:00:00"), AccountCalculator.dueAt(DAY, ZONE, DeadlineRule.MALI_CAR).toEpochMilli());
    }
}

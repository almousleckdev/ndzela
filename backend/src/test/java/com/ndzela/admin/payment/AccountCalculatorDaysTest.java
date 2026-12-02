package com.ndzela.admin.payment;

import com.ndzela.admin.driver.domain.ArrearsLevel;
import com.ndzela.admin.payment.application.AccountCalculator;
import com.ndzela.admin.payment.application.model.AccountDay;
import com.ndzela.admin.payment.application.model.AccountEntry;
import com.ndzela.admin.payment.application.model.AccountIncident;
import com.ndzela.admin.payment.application.model.AccountInput;
import com.ndzela.admin.payment.application.model.AccountLeave;
import com.ndzela.admin.payment.application.model.AccountState;
import com.ndzela.admin.payment.domain.DayIncidentKind;
import com.ndzela.admin.payment.domain.DayStatus;
import com.ndzela.admin.payment.domain.LedgerEntryType;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

// How rent days are charged and settled: incidents, deadlines, credit order, leave and reversals
class AccountCalculatorDaysTest extends AbstractAccountCalculatorTest {
    @Test
    void aHalfDayCostsHalfTheRentAndAStopCostsNothing() {
        // Thursday 1, Friday 2 and Saturday 3 are each due the next day at noon: 23 000 + 11 500 (half) + 0 (stop).
        AccountState state = stateWith("2026-10-04T13:00:00", List.of(new AccountIncident(LocalDate.of(2026, 10, 2), DayIncidentKind.HALF_DAY), new AccountIncident(LocalDate.of(2026, 10, 3), DayIncidentKind.STOP)));

        assertEquals(0, new BigDecimal("34500").compareTo(state.overdueAmount()));
        assertEquals(2, state.unpaid());
    }

    @Test
    void payingWhatIsLeftAfterAnIncidentClearsTheAccount() {
        AccountState state = stateWith("2026-10-04T13:00:00", List.of(new AccountIncident(LocalDate.of(2026, 10, 2), DayIncidentKind.HALF_DAY), new AccountIncident(LocalDate.of(2026, 10, 3), DayIncidentKind.STOP)),
                payment("2026-10-04T14:00:00", 34500));

        assertEquals(0, state.overdueAmount().signum());
        assertEquals(ArrearsLevel.NONE, state.level());
        assertEquals(2, state.paidOnTime() + state.paidLate());
    }

    @Test
    void anIncidentOnASundayChangesNothingBecauseSundayIsAlreadyFree() {
        AccountState with = stateWith("2026-10-05T13:00:00", List.of(new AccountIncident(LocalDate.of(2026, 10, 4), DayIncidentKind.STOP)));
        AccountState without = stateWith("2026-10-05T13:00:00", List.of());

        assertEquals(0, without.overdueAmount().compareTo(with.overdueAmount()));
    }

    @Test
    void nothingIsOwedBeforeTheFirstDeadline() {
        AccountState state = stateAt("2026-10-01T11:59:00");
        assertEquals(ArrearsLevel.NONE, state.level());
        assertEquals(0, state.days().size());
        assertEquals(1, state.awaitingDays(), "the first rent day is open from midnight, due at noon");
        assertEquals(0, state.overdueAmount().signum());
    }

    @Test
    void aContractSignedTodayOwesNothingTodayAndItsFirstRentIsDueTheDayAfterAtNoon() {
        LocalDate friday = LocalDate.of(2026, 11, 6);
        java.util.function.Function<String, AccountState> at = now -> AccountCalculator.compute(new AccountInput(friday, friday.plusDays(2000), null, RENT, List.of(), List.of(), List.of(), ZONE, at(now)));

        AccountState signedToday = at.apply("2026-11-06T20:00:00");
        assertEquals(0, signedToday.days().size());
        assertEquals(0, signedToday.awaitingDays());
        assertEquals(ArrearsLevel.NONE, signedToday.level());

        AccountState tomorrowMorning = at.apply("2026-11-07T00:00:00");
        assertEquals(0, tomorrowMorning.unpaid());
        assertEquals(1, tomorrowMorning.awaitingDays(), "tomorrow's rent is payable from midnight");

        AccountState sundayMorning = at.apply("2026-11-08T06:00:00");
        assertEquals(0, sundayMorning.unpaid(), "Saturday's rent is due on Sunday at noon");
        assertEquals(1, sundayMorning.awaitingDays(), "Sunday carries no rent of its own");

        AccountState sundayAfterNoon = at.apply("2026-11-08T12:01:00");
        assertEquals(1, sundayAfterNoon.unpaid());
        assertEquals(LocalDate.of(2026, 11, 7), sundayAfterNoon.days().get(0).day());
        assertEquals(0, sundayAfterNoon.awaitingDays());
    }

    // ADR-0052: a contract whose start day is itself billable, signed before noon, owes a full day for it.
    @Test
    void aContractThatBillsItsStartDaySignedBeforeNoonOwesAFullDayToday() {
        AccountState signedMorning = stateSignedAt("2026-09-30T09:00:00", "2026-09-30T10:00:00");
        assertEquals(0, signedMorning.days().size());
        assertEquals(1, signedMorning.awaitingDays(), "today's rent is already open, due tomorrow at noon");
        assertEquals(0, new BigDecimal("23000").compareTo(signedMorning.awaitingAmount()), "signed before noon: a full day");

        AccountState dueTomorrow = stateSignedAt("2026-09-30T09:00:00", "2026-10-01T12:01:00");
        assertEquals(1, dueTomorrow.unpaid());
        assertEquals(0, new BigDecimal("23000").compareTo(dueTomorrow.overdueAmount()));
    }

    // ADR-0052: signed from noon on, the start day owes only a half day, still due the next day at noon like any other day.
    @Test
    void aContractThatBillsItsStartDaySignedFromNoonOnOwesOnlyAHalfDayToday() {
        AccountState signedAfternoon = stateSignedAt("2026-09-30T13:00:00", "2026-09-30T14:00:00");
        assertEquals(1, signedAfternoon.awaitingDays(), "today's half-day rent is already payable");
        assertEquals(0, new BigDecimal("11500").compareTo(signedAfternoon.awaitingAmount()), "signed from noon on: a half day");

        AccountState dueTomorrow = stateSignedAt("2026-09-30T13:00:00", "2026-10-01T12:01:00");
        assertEquals(1, dueTomorrow.unpaid());
        assertEquals(0, new BigDecimal("11500").compareTo(dueTomorrow.overdueAmount()));
    }

    @Test
    void theDaysAwaitingTheirDeadlineAreListedWithTheirDate() {
        AccountState state = stateAt("2026-10-01T11:00:00");

        assertEquals(1, state.awaitingCharges().size());
        assertEquals(LocalDate.of(2026, 10, 1), state.awaitingCharges().get(0).day());
        assertEquals(0, state.awaitingCharges().get(0).amount().compareTo(RENT));
    }

    @Test
    void theLevelFollowsTheNumberOfUnpaidDaysLikeThePreviousPlatform() {
        assertEquals(ArrearsLevel.NONE, stateAt("2026-10-02T11:59:00").level(), "the first rent is only due the next day at noon");
        assertEquals(ArrearsLevel.YELLOW, stateAt("2026-10-02T12:00:00").level(), "one unpaid day: reminder");
        assertEquals(ArrearsLevel.YELLOW, stateAt("2026-10-03T11:59:00").level(), "waiting longer does not raise the level");
        assertEquals(ArrearsLevel.DARK_YELLOW, stateAt("2026-10-03T12:00:00").level(), "two unpaid days: urgent");
        assertEquals(ArrearsLevel.RED, stateAt("2026-10-04T12:00:00").level(), "three unpaid days: suspension");
        assertEquals(ArrearsLevel.RED, stateAt("2026-10-20T12:00:00").level());
    }

    @Test
    void yesterdaysAndTodaysRentAreOwedBeforeTheirDeadlineButNotLateYet() {
        AccountState morning = stateAt("2026-10-03T06:00:00");
        assertEquals(1, morning.unpaid(), "the rent of Oct 1 was due on Oct 2 at noon");
        assertEquals(2, morning.awaitingDays(), "the rents of Oct 2 (due today at noon) and Oct 3 (due tomorrow) are open");
        assertEquals(0, new BigDecimal("46000").compareTo(morning.awaitingAmount()));
        assertEquals(ArrearsLevel.YELLOW, morning.level(), "the level counts late days only");

        AccountState afterNoon = stateAt("2026-10-03T12:00:00");
        assertEquals(2, afterNoon.unpaid());
        assertEquals(1, afterNoon.awaitingDays());
    }

    @Test
    void creditCoversTheOldestDayFirstThenTheAwaitingOne() {
        AccountState onePaid = stateAt("2026-10-02T06:00:00", payment("2026-10-02T05:00:00", 23000));
        assertEquals(0, onePaid.unpaid());
        assertEquals(1, onePaid.awaitingDays(), "the payment settled the oldest day");
        AccountState bothPaid = stateAt("2026-10-02T06:00:00", payment("2026-10-02T05:00:00", 46000));
        assertEquals(0, bothPaid.unpaid());
        assertEquals(0, bothPaid.awaitingDays());
    }

    @Test
    void saturdaysRentIsOpenUntilSundayNoonAndMondayStartsANewRentDay() {
        assertEquals(1, stateAt("2026-10-04T06:00:00").awaitingDays(), "Sunday is not billed, Saturday's rent is due on Sunday at noon");
        assertEquals(0, stateAt("2026-10-04T12:00:00").awaitingDays(), "Saturday's rent is now late");
        assertEquals(1, stateAt("2026-10-05T06:00:00").awaitingDays(), "Monday's rent is open from midnight");
    }

    @Test
    void payingADayLowersTheLevelAgain() {
        assertEquals(ArrearsLevel.DARK_YELLOW, stateAt("2026-10-04T12:00:00", payment("2026-10-04T08:00:00", 23000)).level());
        assertEquals(ArrearsLevel.NONE, stateAt("2026-10-04T12:00:00", payment("2026-10-04T08:00:00", 69000)).level());
    }

    @Test
    void sundayIsNotBilledAndEachRentIsDueTheNextDayAtNoon() {
        AccountState state = AccountCalculator.compute(new AccountInput(LocalDate.of(2026, 10, 2), START.plusDays(2000), null, RENT, List.of(), List.of(), List.of(), ZONE, at("2026-10-08T13:00:00")));
        List<LocalDate> days = state.days().stream().map(AccountDay::day).toList();
        assertEquals(List.of(LocalDate.of(2026, 10, 3), LocalDate.of(2026, 10, 5), LocalDate.of(2026, 10, 6), LocalDate.of(2026, 10, 7)), days, "Saturday, Monday, Tuesday and Wednesday; no Sunday");
        assertEquals(at("2026-10-04T12:00:00"), state.days().get(0).dueAt(), "Saturday's rent is due Sunday at noon");
    }

    @Test
    void paymentsSettleTheOldestDayFirstAndWholeDaysOnly() {
        AccountState state = stateAt("2026-10-04T13:00:00", payment("2026-10-01T09:00:00", 23000));
        assertEquals(DayStatus.PAID_ON_TIME, state.days().get(0).status(), "paid before its deadline");
        assertEquals(DayStatus.UNPAID, state.days().get(1).status());
        assertEquals(0, new BigDecimal("46000").compareTo(state.overdueAmount()), "Friday and Saturday remain");

        AccountState partial = stateAt("2026-10-04T13:00:00", payment("2026-10-04T13:00:00", 10000));
        assertEquals(0, new BigDecimal("69000").compareTo(partial.overdueAmount()), "less than a day settles nothing");
        assertEquals(0, new BigDecimal("10000").compareTo(partial.credit()), "and is kept as credit");

        AccountState completed = stateAt("2026-10-04T14:00:00", payment("2026-10-04T13:00:00", 10000), payment("2026-10-04T13:30:00", 13000));
        assertEquals(DayStatus.PAID_LATE, completed.days().get(0).status(), "the second payment completes the day, after the deadline");
        assertEquals(at("2026-10-04T13:30:00"), completed.days().get(0).settledAt());
    }

    @Test
    void anAdvancePaymentCountsAsOnTime() {
        AccountState state = stateAt("2026-10-02T13:00:00", payment("2026-10-01T08:00:00", 23000));
        assertEquals(DayStatus.PAID_ON_TIME, state.days().get(0).status());
        assertEquals(ArrearsLevel.NONE, state.level());
    }

    @Test
    void aReversedPaymentNoLongerCounts() {
        AccountEntry paid = payment("2026-10-01T09:00:00", 23000);
        AccountEntry reversal = new AccountEntry(UUID.randomUUID(), LedgerEntryType.REVERSAL, BigDecimal.valueOf(23000), at("2026-10-01T10:00:00"), paid.id(), null);
        AccountState state = stateAt("2026-10-02T13:00:00", paid, reversal);
        assertEquals(DayStatus.UNPAID, state.days().get(0).status());
        assertEquals(0, new BigDecimal("23000").compareTo(state.overdueAmount()));
    }

    @Test
    void leaveDaysCarryNoRent() {
        AccountState state = stateAt("2026-10-06T13:00:00", List.of(new AccountLeave(LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 2))), List.of());
        assertEquals(List.of(LocalDate.of(2026, 10, 3), LocalDate.of(2026, 10, 5)), state.days().stream().map(AccountDay::day).toList(), "1 and 2 October waived, Sunday skipped");
    }

    @Test
    void aWaiverSettlesLikeAPayment() {
        AccountEntry waiver = new AccountEntry(UUID.randomUUID(), LedgerEntryType.WAIVER, RENT, at("2026-10-02T15:00:00"), null, null);
        AccountState state = stateAt("2026-10-02T16:00:00", waiver);
        assertEquals(DayStatus.PAID_LATE, state.days().get(0).status());
        assertEquals(ArrearsLevel.NONE, state.level());
    }
}

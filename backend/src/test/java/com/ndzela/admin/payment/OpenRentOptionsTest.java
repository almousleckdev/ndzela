package com.ndzela.admin.payment;

import com.ndzela.admin.payment.application.OpenRent;
import com.ndzela.admin.payment.application.PaymentDayAllocator;
import com.ndzela.admin.payment.application.PaymentSelection;
import com.ndzela.admin.payment.application.model.AccountState;
import com.ndzela.admin.payment.application.model.PaymentOption;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

// Yesterday's open rent comes as one extra choice after the late-day rule, so it never forces a driver to pay everything.
class OpenRentOptionsTest extends AbstractAccountCalculatorTest {
    private static final String SUNDAY_MORNING = "2026-10-04T08:00:00";
    private static final LocalDate SATURDAY = LocalDate.of(2026, 10, 3);

    private static List<Integer> amounts(AccountState state) {
        return PaymentSelection.withOpenRent(PaymentSelection.options(state, Set.of()), state, OpenRent.ofEarlierDays(state, LocalDate.of(2026, 10, 4)))
                .stream().map(option -> option.amount().intValue()).toList();
    }

    @Test
    void onlyYesterdayIsOpenOnSundayMorning() {
        AccountState state = stateAt(SUNDAY_MORNING);

        assertEquals(List.of(SATURDAY), OpenRent.ofEarlierDays(state, LocalDate.of(2026, 10, 4)).stream().map(charge -> charge.day()).toList());
    }

    @Test
    void todaysRentIsNeverCounted() {
        AccountState state = stateAt("2026-10-01T08:00:00");

        assertEquals(List.of(), OpenRent.ofEarlierDays(state, LocalDate.of(2026, 10, 1)));
    }

    @Test
    void twoLateDaysKeepTheirChoicesAndGetOneMoreWithSaturday() {
        assertEquals(List.of(23000, 46000, 69000), amounts(stateAt(SUNDAY_MORNING)));
    }

    @Test
    void saturdayAloneIsOneChoice() {
        assertEquals(List.of(23000), amounts(stateAt(SUNDAY_MORNING, payment("2026-10-03T09:00:00", 46000))));
    }

    @Test
    void creditAlreadyPaidTowardsSaturdayIsDeducted() {
        assertEquals(List.of(13000), amounts(stateAt(SUNDAY_MORNING, payment("2026-10-03T09:00:00", 56000))));
    }

    @Test
    void aPaymentThatCoversAnOpenDayListsItAsSettled() {
        AccountState before = stateAt(SUNDAY_MORNING, payment("2026-10-03T09:00:00", 46000));
        AccountState after = stateAt(SUNDAY_MORNING, payment("2026-10-03T09:00:00", 46000), payment("2026-10-04T07:00:00", 23000));

        assertEquals(List.of(SATURDAY), PaymentDayAllocator.allocate(before, after, at("2026-10-04T07:00:00")).stream().map(day -> day.day()).toList());
    }

    private static List<PaymentOption> withAllowed(Set<LocalDate> allowed) {
        AccountState state = stateAt("2026-10-06T08:00:00");
        return PaymentSelection.withOpenRent(PaymentSelection.options(state, allowed), state, OpenRent.ofEarlierDays(state, LocalDate.of(2026, 10, 6)));
    }

    @Test
    void daysStaffAllowedThatLeaveLateRentUnpaidGetNoOpenRentChoice() {
        assertEquals(1, withAllowed(Set.of(LocalDate.of(2026, 10, 1))).size());
    }

    @Test
    void whenTheAllowedDaysCoverEveryLateDayPayingEverythingIsOffered() {
        List<PaymentOption> options = withAllowed(Set.of(LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 2), LocalDate.of(2026, 10, 3)));

        assertEquals(4, options.size());
        assertEquals(92000, options.get(3).amount().intValue());
        assertEquals(List.of(), options.get(3).chosen());
    }
}

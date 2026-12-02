package com.ndzela.admin.freecharging;

import com.ndzela.admin.freecharging.application.FreeChargingEligibility;
import com.ndzela.admin.freecharging.domain.EligibilityReason;
import com.ndzela.admin.freecharging.domain.FreeChargingAgreement;
import com.ndzela.admin.payment.application.AccountQueryService;
import com.ndzela.admin.payment.application.model.PayableDays;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

// ADR-0050: on the free day a gratuité driver may pay yesterday's still open rent, and must have paid it to charge free.
class OpenRentUnlockTest extends AbstractFreeChargingTest {
    private static final ZoneId ZONE = ZoneId.of("Africa/Libreville");
    private static final LocalDate SUNDAY = LocalDate.of(2026, 11, 22);
    private static final String SUNDAY_EARLY = "2026-11-22T00:30:00";

    @Autowired private FreeChargingEligibility eligibility;
    @Autowired private AccountQueryService accounts;

    @BeforeEach
    void saturdayIsTheOnlyRentDay() {
        jdbc.update("update contracts set start_date = date '2026-11-20', end_date = date '2027-11-20', start_day_billable = false where driver_id = ?", linkedDriver);
    }

    private static Instant at(String local) {
        return LocalDateTime.parse(local).atZone(ZONE).toInstant();
    }

    private FreeChargingAgreement grant() {
        return inGabon(() -> agreements.create(linkedDriver, SUNDAY.minusDays(30), null, null));
    }

    private EligibilityReason reason(String when) {
        return inGabon(() -> eligibility.check("cust-" + linkedDriver, at(when))).reason();
    }

    private PayableDays payable(String when) {
        return inGabon(() -> accounts.payable(linkedDriver, at(when)));
    }

    private void paySaturdayAt(String local) {
        jdbc.update("insert into ledger_entries (id, country_id, contract_id, driver_id, entry_type, amount, method, reference, recorded_by, created_at) "
                + "select gen_random_uuid(), country_id, id, driver_id, 'PAYMENT', daily_rent, 'CASH', 'open-rent-test', 'test', ?::timestamptz "
                + "from contracts where driver_id = ?", at(local).toString(), linkedDriver);
    }

    private void assertNothingOffered(String when) {
        PayableDays payable = payable(when);
        assertTrue(payable.options().isEmpty());
        assertFalse(payable.unlocksFreeCharge());
    }

    @Test
    void anUnpaidSaturdayBlocksTheFreeChargeFromMidnight() {
        grant();

        assertEquals(EligibilityReason.RENT_TO_PAY, reason(SUNDAY_EARLY));
    }

    @Test
    void payingSaturdayUnlocksTheFreeChargeAndLeavesNothingToOffer() {
        grant();
        paySaturdayAt("2026-11-22T00:10:00");

        assertEquals(EligibilityReason.ELIGIBLE, reason(SUNDAY_EARLY));
        assertNothingOffered(SUNDAY_EARLY);
    }

    @Test
    void aGratuiteDriverIsOfferedSaturdayFromMidnightUntilItsNoonDeadline() {
        grant();

        PayableDays payable = payable("2026-11-22T00:00:00");

        assertEquals(List.of(1), payable.options().stream().map(option -> option.days()).toList());
        assertEquals(at("2026-11-22T12:00:00"), payable.settleBy());
        assertTrue(payable.unlocksFreeCharge());
    }

    @Test
    void aDriverWithoutGratuiteIsOfferedNothingBeforeNoon() {
        assertNothingOffered(SUNDAY_EARLY);
    }

    @Test
    void aSuspendedAgreementOffersNothing() {
        FreeChargingAgreement agreement = grant();
        inGabon(() -> agreements.suspend(agreement.getId()));

        assertNothingOffered(SUNDAY_EARLY);
    }

    @Test
    void anOtherDayThanTheFreeDayOffersNothing() {
        grant();

        assertNothingOffered("2026-11-21T08:00:00");
    }

    @Test
    void onceLateSaturdayIsAnOrdinaryLateDay() {
        grant();

        PayableDays payable = payable("2026-11-22T12:30:00");

        assertEquals(1, payable.options().size());
        assertFalse(payable.unlocksFreeCharge());
        assertEquals(EligibilityReason.UNPAID_DAYS, reason("2026-11-22T12:30:00"));
    }

    @Test
    void aDriverNoLongerLinkedToZellaIsOfferedNothing() {
        grant();
        jdbc.update("delete from id_tags where driver_id = ?", linkedDriver);

        assertNothingOffered(SUNDAY_EARLY);
    }

    @Test
    void aDriverWithoutAnActiveContractNeverChargesFree() {
        grant();
        jdbc.update("update contracts set status = 'TERMINATED' where driver_id = ?", linkedDriver);

        assertEquals(EligibilityReason.NO_ACTIVE_CONTRACT, reason(SUNDAY_EARLY));
    }
}

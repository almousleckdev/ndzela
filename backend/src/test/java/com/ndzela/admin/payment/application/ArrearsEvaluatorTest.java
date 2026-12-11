package com.ndzela.admin.payment.application;

import com.ndzela.admin.audit.application.AuditService;
import com.ndzela.admin.contract.api.dto.ContractResponse;
import com.ndzela.admin.contract.application.ContractService;
import com.ndzela.admin.contract.domain.ContractStatus;
import com.ndzela.admin.country.domain.CountryRepository;
import com.ndzela.admin.driver.application.DriverArrearsService;
import com.ndzela.admin.driver.application.model.DriverRef;
import com.ndzela.admin.driver.domain.ArrearsLevel;
import com.ndzela.admin.driver.domain.DriverStatus;
import com.ndzela.admin.notification.application.NotificationService;
import com.ndzela.admin.payment.application.model.AccountDay;
import com.ndzela.admin.payment.application.model.AccountState;
import com.ndzela.admin.payment.domain.ArrearsEventRepository;
import com.ndzela.admin.payment.domain.DayStatus;
import com.ndzela.admin.payment.domain.LedgerEntryRepository;
import com.ndzela.admin.vehicle.application.VehicleService;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

// Mali moto's two end states, reached from ArrearsEvaluator.evaluate once the ordinary arrears steps
// (reminder, urgent, suspension) have run: a 6-consecutive-unpaid-day rupture ends the contract; short
// of that, a newly reached RED level restarts the ownership streak, and 18 unbroken months completes it.
@ExtendWith(MockitoExtension.class)
class ArrearsEvaluatorTest {
    private static final ZoneId ZONE = ZoneId.of("Africa/Bamako");
    private static final UUID DRIVER_ID = UUID.randomUUID();
    private static final UUID COUNTRY_ID = UUID.randomUUID();
    private static final UUID CONTRACT_ID = UUID.randomUUID();

    @Mock ContractService contractService;
    @Mock DriverArrearsService driverArrears;
    @Mock AccountService accounts;
    @Mock LedgerEntryRepository ledger;
    @Mock ArrearsEventRepository events;
    @Mock CountryRepository countries;
    @Mock VehicleService vehicleService;
    @Mock NotificationService notifications;
    @Mock ArrearsMailer mailer;
    @Mock ArrearsSuspensionSync suspensionSync;
    @Mock AuditService audit;

    private ArrearsEvaluator evaluator() {
        return new ArrearsEvaluator(contractService, driverArrears, accounts, ledger, events, countries, vehicleService, notifications, mailer, suspensionSync, audit);
    }

    private static ContractResponse motoContract(ContractStatus status, LocalDate streakStartedAt) {
        return new ContractResponse(CONTRACT_ID, "SKY-00000001", status, UUID.randomUUID(), DRIVER_ID, null, LocalDate.of(2026, 1, 1), null, 0, true,
                new BigDecimal("3950"), new BigDecimal("23700"), null, 0, null, null, null, null, "ML-MOTO-1", streakStartedAt);
    }

    private static DriverRef driverRef() {
        return new DriverRef(DRIVER_ID, COUNTRY_ID, "A", "B", null, null, DriverStatus.ACTIVE, ArrearsLevel.NONE, BigDecimal.ZERO, null, 0, 0, 0, BigDecimal.ZERO);
    }

    private static AccountDay unpaidDay(int offset) {
        return new AccountDay(LocalDate.of(2026, 10, 1).plusDays(offset), Instant.now(), new BigDecimal("3950"), DayStatus.UNPAID, null);
    }

    private void commonStubs(ContractResponse contract, int unpaidCount) {
        when(contractService.get(CONTRACT_ID)).thenReturn(contract);
        when(driverArrears.lock(DRIVER_ID)).thenReturn(driverRef());
        List<AccountDay> days = java.util.stream.IntStream.range(0, unpaidCount).mapToObj(ArrearsEvaluatorTest::unpaidDay).toList();
        AccountState state = new AccountState(days, new BigDecimal("3950").multiply(BigDecimal.valueOf(unpaidCount)), BigDecimal.ZERO, null, unpaidCount == 0 ? ArrearsLevel.NONE : ArrearsLevel.RED,
                List.of(), 0, 0, unpaidCount, 0, BigDecimal.ZERO, List.of(), BigDecimal.ZERO, BigDecimal.ZERO, List.of());
        when(accounts.state(eq(COUNTRY_ID), eq(contract), any())).thenReturn(state);
        when(accounts.zoneOf(COUNTRY_ID)).thenReturn(ZONE);
        org.mockito.Mockito.lenient().when(events.recordOnce(any(), any(), any(), any(), any())).thenReturn(1);
    }

    @Test
    void sixConsecutiveUnpaidDaysTerminatesTheMotoContractOnceNotAgain() {
        ContractResponse active = motoContract(ContractStatus.ACTIVE, LocalDate.of(2026, 1, 1));
        commonStubs(active, 6);

        evaluator().evaluate(CONTRACT_ID, Instant.now());

        verify(contractService, times(1)).terminateActive(DRIVER_ID, "Rupture : six jours d'impayés consécutifs (moto)");

        ContractResponse terminated = motoContract(ContractStatus.TERMINATED, LocalDate.of(2026, 1, 1));
        commonStubs(terminated, 6);
        evaluator().evaluate(CONTRACT_ID, Instant.now());

        verify(contractService, times(1)).terminateActive(eq(DRIVER_ID), any());
    }

    @Test
    void reachingRedForTheFirstTimeRestartsTheOwnershipStreak() {
        ContractResponse active = motoContract(ContractStatus.ACTIVE, LocalDate.of(2026, 1, 1));
        commonStubs(active, 3);

        evaluator().evaluate(CONTRACT_ID, Instant.now());

        verify(contractService).resetOwnershipStreak(eq(CONTRACT_ID), any());
    }

    @Test
    void eighteenUnbrokenMonthsCompletesTheOwnershipTransferOnceNotAgain() {
        LocalDate today = LocalDate.of(2027, 7, 15);
        Instant now = today.atStartOfDay(ZONE).toInstant();
        ContractResponse active = motoContract(ContractStatus.ACTIVE, LocalDate.of(2026, 1, 15));
        commonStubs(active, 0);

        evaluator().evaluate(CONTRACT_ID, now);

        verify(contractService, times(1)).completeWithOwnershipTransfer(CONTRACT_ID);

        ContractResponse completed = motoContract(ContractStatus.COMPLETED, LocalDate.of(2026, 1, 15));
        commonStubs(completed, 0);
        evaluator().evaluate(CONTRACT_ID, now);

        verify(contractService, times(1)).completeWithOwnershipTransfer(any());
    }
}

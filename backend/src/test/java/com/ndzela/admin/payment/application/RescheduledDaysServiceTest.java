package com.ndzela.admin.payment.application;

import com.ndzela.admin.audit.application.AuditService;
import com.ndzela.admin.common.exception.BusinessRuleViolationException;
import com.ndzela.admin.contract.api.dto.ContractResponse;
import com.ndzela.admin.contract.application.ContractService;
import com.ndzela.admin.contract.domain.ContractStatus;
import com.ndzela.admin.driver.application.DriverArrearsService;
import com.ndzela.admin.driver.application.model.DriverRef;
import com.ndzela.admin.payment.domain.RescheduledDayRepository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

// Rescheduling pushes an unpaid day to a working day after the contract's end; an open-ended contract
// (Mali's car/moto) has no end to push past.
@ExtendWith(MockitoExtension.class)
class RescheduledDaysServiceTest {
    @Mock RescheduledDayRepository rescheduled;
    @Mock DriverArrearsService driverArrears;
    @Mock ContractService contractService;
    @Mock AccountService accounts;
    @Mock AuditService audit;

    @Test
    void reschedulingIsRefusedForAnOpenEndedContract() {
        RescheduledDaysService service = new RescheduledDaysService(rescheduled, driverArrears, contractService, accounts, audit);
        UUID driverId = UUID.randomUUID();
        UUID countryId = UUID.randomUUID();
        when(driverArrears.lock(driverId)).thenReturn(new DriverRef(driverId, countryId, "A", "B", null, null, null, null, null, null, 0, 0, 0, null));
        ContractResponse openEnded = new ContractResponse(UUID.randomUUID(), "SKY-00000001", ContractStatus.ACTIVE, countryId, driverId, UUID.randomUUID(),
                java.time.LocalDate.now(), null, 0, true, java.math.BigDecimal.TEN, java.math.BigDecimal.ZERO, null, 0, null, null, null, null, "ML-CAR-1", java.time.LocalDate.now());
        when(contractService.activeOf(List.of(driverId))).thenReturn(Map.of(driverId, openEnded));

        assertThrows(BusinessRuleViolationException.class, () -> service.reschedule(driverId, List.of(java.time.LocalDate.now()), "Panne"));
    }
}

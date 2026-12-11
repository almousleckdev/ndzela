package com.ndzela.admin.driver.application;

import com.ndzela.admin.audit.application.AuditService;
import com.ndzela.admin.contract.application.ContractService;
import com.ndzela.admin.contract.application.model.ContractSeed;
import com.ndzela.admin.driver.domain.Civility;
import com.ndzela.admin.driver.domain.Driver;
import com.ndzela.admin.driver.domain.IdType;
import com.ndzela.admin.driver.domain.LicenceCategory;
import com.ndzela.admin.driver.domain.Relationship;
import com.ndzela.admin.driver.domain.VehicleAssignmentRepository;
import com.ndzela.admin.tenant.TenantHolder;
import com.ndzela.admin.tenant.model.TenantContext;
import com.ndzela.admin.vehicle.api.dto.VehicleResponse;
import com.ndzela.admin.vehicle.application.VehicleService;
import com.ndzela.admin.vehicle.domain.VehicleStatus;
import com.ndzela.admin.vehicle.domain.VehicleType;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DriverAssignmentServiceTest {
    @Mock
    private VehicleAssignmentRepository assignments;
    @Mock
    private VehicleService vehicleService;
    @Mock
    private ContractService contractService;
    @Mock
    private AuditService audit;
    @Mock
    private DriverPauseService pauses;
    @Mock
    private VehicleUsageService usage;

    private DriverAssignmentService service;
    private final UUID countryId = UUID.randomUUID();
    private final UUID vehicleId = UUID.randomUUID();
    private final UUID driverId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        service = new DriverAssignmentService(assignments, vehicleService, contractService, audit, pauses, usage);
        lenient().when(assignments.findByDriverIdAndEndedAtIsNull(driverId)).thenReturn(Optional.empty());
        lenient().when(contractService.activeOf(java.util.List.of(driverId))).thenReturn(Map.of());
        lenient().when(vehicleService.reserve(vehicleId)).thenReturn(vehicle());
    }

    private Driver driver() {
        return Driver.builder().id(driverId)
                .civility(Civility.MALE).lastName("Doe").firstName("John")
                .idType(IdType.NATIONAL_ID).idNumber("ID1")
                .licenceNumber("LIC1").licenceCategory(LicenceCategory.B)
                .emergencyLastName("Doe").emergencyFirstName("Jane").emergencyPhone("0700000000")
                .emergencyRelationship(Relationship.SPOUSE).emergencyAddress("Addr")
                .build();
    }

    private VehicleResponse vehicle() {
        return new VehicleResponse(vehicleId, "V-1", "Dongfeng", "Berline", 2026, "PL-1", "Blanc", null,
                BigDecimal.ZERO, new BigDecimal("23000"), VehicleStatus.ASSIGNED, null, VehicleType.CAR, null, null);
    }

    private int seededUsedDays() {
        ArgumentCaptor<ContractSeed> captor = ArgumentCaptor.forClass(ContractSeed.class);
        verify(contractService).open(captor.capture());
        return captor.getValue().usedDays();
    }

    // ADR-0058: carrying over a used vehicle's days is automatic, never an opt-in staff decision.
    @Test
    void aUsedVehicleAlwaysCarriesItsDaysIntoTheNewContract() {
        when(usage.usedDaysOf(vehicleId)).thenReturn(200);

        TenantHolder.callAs(TenantContext.country(countryId), () -> {
            service.assign(driver(), vehicleId, new BigDecimal("250000"), null);
            return null;
        });

        assertEquals(200, seededUsedDays());
    }

    @Test
    void aNeverUsedVehicleOpensAFreshTwelveHundredAndFortyEightDayContract() {
        when(usage.usedDaysOf(vehicleId)).thenReturn(0);

        TenantHolder.callAs(TenantContext.country(countryId), () -> {
            service.assign(driver(), vehicleId, new BigDecimal("250000"), null);
            return null;
        });

        assertEquals(0, seededUsedDays());
    }
}

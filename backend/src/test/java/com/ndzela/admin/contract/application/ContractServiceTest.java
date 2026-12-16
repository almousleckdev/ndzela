package com.ndzela.admin.contract.application;

import com.ndzela.admin.audit.application.AuditService;
import com.ndzela.admin.contract.api.dto.ContractResponse;
import com.ndzela.admin.contract.api.dto.ContractTerms;
import com.ndzela.admin.contract.application.model.ContractSeed;
import com.ndzela.admin.contract.domain.Contract;
import com.ndzela.admin.contract.domain.ContractRepository;
import com.ndzela.admin.contract.domain.ContractStatus;
import com.ndzela.admin.contract.domain.snapshot.ContractSnapshot;
import com.ndzela.admin.contract.domain.snapshot.SnapshotDocuments;
import com.ndzela.admin.contract.domain.snapshot.SnapshotEmergency;
import com.ndzela.admin.contract.domain.snapshot.SnapshotLicence;
import com.ndzela.admin.contract.domain.snapshot.SnapshotLocataire;
import com.ndzela.admin.contract.domain.snapshot.SnapshotTraining;
import com.ndzela.admin.contract.domain.snapshot.SnapshotVehicle;
import com.ndzela.admin.country.domain.Country;
import com.ndzela.admin.country.domain.CountryRepository;
import com.ndzela.admin.tenant.TenantHolder;
import com.ndzela.admin.tenant.model.TenantContext;
import com.ndzela.admin.vehicle.api.dto.VehicleResponse;
import com.ndzela.admin.vehicle.application.VehicleService;
import com.ndzela.admin.vehicle.domain.VehicleStatus;
import com.ndzela.admin.vehicle.domain.VehicleType;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ContractServiceTest {
    @Mock
    private ContractRepository contracts;
    @Mock
    private ContractNumbering numbering;
    @Mock
    private CountryRepository countries;
    @Mock
    private VehicleService vehicleService;
    @Mock
    private AuditService audit;

    private ContractService service;
    private final UUID countryId = UUID.randomUUID();
    private final UUID vehicleId = UUID.randomUUID();
    private final UUID driverId = UUID.randomUUID();
    private final Instant morning = Instant.parse("2026-01-05T08:00:00Z"); // before noon in both Libreville (UTC+1) and Bamako (UTC)

    @BeforeEach
    void setUp() {
        service = new ContractService(contracts, numbering, countries, vehicleService, new tools.jackson.databind.ObjectMapper(), audit);
        lenient().when(numbering.next(any())).thenReturn("NDZ-00000001");
        // Mimics JPA assigning the @GeneratedValue id in place on save, which a mocked repository never does.
        lenient().when(contracts.saveAndFlush(any())).thenAnswer(invocation -> {
            com.ndzela.admin.contract.domain.Contract saved = invocation.getArgument(0);
            saved.setId(UUID.randomUUID());
            return saved;
        });
    }

    private Country gabon() {
        return Country.builder().id(countryId).code("GA").timezone("Africa/Libreville").contractPrefix("NDZ-").build();
    }

    private Country mali() {
        return Country.builder().id(countryId).code("ML").timezone("Africa/Bamako").contractPrefix("MLI-").build();
    }

    private VehicleResponse vehicle(VehicleType type) {
        return new VehicleResponse(vehicleId, "V-1", "Dongfeng", "Berline", 2026, "PL-1", "Blanc", null,
                BigDecimal.ZERO, new BigDecimal("23000"), VehicleStatus.ASSIGNED, null, type, null, null);
    }

    private ContractSnapshot snapshot() {
        return new ContractSnapshot(null,
                new SnapshotLocataire("M", "Doe", "John", null, null, null, "CNI", "1", null, null, null, null, null, null, null, null),
                new SnapshotLicence("L1", "B", null),
                new SnapshotEmergency("Doe", "Jane", "0700000000", "SPOUSE", null),
                new SnapshotVehicle("Dongfeng", "Berline", "V-1", "PL-1", "Blanc", null, 2026),
                new SnapshotTraining("NDZELA", null, null),
                new SnapshotDocuments(true, true, true, true));
    }

    private ContractSeed seedWithUsedDays(int usedDays) {
        return new ContractSeed(countryId, driverId, vehicleId, new BigDecimal("23000"), new BigDecimal("250000"), snapshot(), usedDays);
    }

    @Test
    void openGabonContractWithUsedDaysProducesTheShortenedBillableDays() {
        when(countries.findById(countryId)).thenReturn(Optional.of(gabon()));
        when(vehicleService.get(vehicleId)).thenReturn(vehicle(VehicleType.CAR));

        ContractResponse response = service.open(seedWithUsedDays(200), morning);

        assertEquals(1048, response.billableDays());
    }

    @Test
    void openMaliContractIgnoresUsedDaysEntirely() {
        when(countries.findById(countryId)).thenReturn(Optional.of(mali()));
        when(vehicleService.get(vehicleId)).thenReturn(vehicle(VehicleType.CAR));

        ContractResponse response = service.open(seedWithUsedDays(200), morning);

        assertEquals(0, response.billableDays());
        assertNull(response.endDate());
        assertNull(response.totalPrice());
    }

    @Test
    void previewWithUsedDaysReturnsTheShortenedTerms() {
        when(countries.findById(countryId)).thenReturn(Optional.of(gabon()));
        when(vehicleService.get(vehicleId)).thenReturn(vehicle(VehicleType.CAR));

        ContractTerms terms = TenantHolder.callAs(TenantContext.country(countryId),
                () -> service.preview(vehicleId, new BigDecimal("250000"), 200, null, null, morning));

        assertEquals(1048, terms.billableDays());
    }

    // ADR-0034: staff may preview the later date they intend to move the start to right after creation.
    @Test
    void previewWithAFutureStartDateUsesItInsteadOfTodayAndNeverHalvesItsFirstDay() {
        when(countries.findById(countryId)).thenReturn(Optional.of(gabon()));
        when(vehicleService.get(vehicleId)).thenReturn(vehicle(VehicleType.CAR));
        Instant afternoon = Instant.parse("2026-01-05T14:00:00Z"); // after noon in Libreville
        java.time.LocalDate futureStart = java.time.LocalDate.of(2026, 1, 10);

        ContractTerms terms = TenantHolder.callAs(TenantContext.country(countryId),
                () -> service.preview(vehicleId, new BigDecimal("250000"), 0, null, futureStart, afternoon));

        assertEquals(futureStart, terms.startDate());
        assertEquals(new BigDecimal("23000").multiply(BigDecimal.valueOf(1248)), terms.totalPrice());
    }

    // ADR-0059: a rent correction is forward-only, so it must remember the old rent and the day it changed.
    @Test
    void correctRentRemembersTheOldRentAndTodayAsTheChangeoverDay() {
        UUID contractId = UUID.randomUUID();
        Contract contract = Contract.builder().id(contractId).contractNumber("NDZ-00000055").status(ContractStatus.ACTIVE)
                .dailyRent(new BigDecimal("10")).deposit(new BigDecimal("300000")).revision(0).build();
        when(contracts.findById(contractId)).thenReturn(Optional.of(contract));
        when(countries.findById(countryId)).thenReturn(Optional.of(gabon()));

        ContractResponse response = TenantHolder.callAs(TenantContext.country(countryId), () -> service.correctRent(contractId, new BigDecimal("23000"), morning));

        assertEquals(new BigDecimal("23000"), response.dailyRent());
        assertEquals(new BigDecimal("10"), response.rentBeforeCorrection());
        assertEquals(morning.atZone(java.time.ZoneId.of("Africa/Libreville")).toLocalDate(), response.rentCorrectedFrom());
    }
}

package com.ndzela.admin.driver.application;

import com.ndzela.admin.driver.domain.Driver;
import com.ndzela.admin.driver.domain.DriverRepository;
import com.ndzela.admin.driver.domain.VehicleAssignment;
import com.ndzela.admin.driver.domain.VehicleAssignmentRepository;
import com.ndzela.admin.vehicle.application.VehicleQueryService;
import com.ndzela.admin.vehicle.application.VehicleService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DriverQueryServiceMatchingIdsTest {
    @Mock private DriverRepository drivers;
    @Mock private VehicleAssignmentRepository assignments;
    @Mock private DriverLeaveService leaveService;
    @Mock private com.ndzela.admin.contract.application.ContractService contractService;
    @Mock private DriverFilters filters;
    @Mock private VehicleService vehicleService;
    @Mock private VehicleQueryService vehicleQueryService;

    private DriverQueryService service;

    @BeforeEach
    void setUp() {
        service = new DriverQueryService(drivers, assignments, leaveService, contractService, filters, vehicleService, vehicleQueryService);
    }

    @Test
    void returnsNoIdsForABlankQueryWithoutTouchingTheDatabase() {
        assertTrue(service.matchingIds("  ").isEmpty());
        verifyNoInteractions(drivers, filters, vehicleQueryService);
    }

    @Test
    void resolvesIdsThroughTheSharedDriverFilterSpec() {
        UUID id = UUID.randomUUID();
        Specification<Driver> spec = (root, query, cb) -> cb.conjunction();
        when(filters.spec(null, null, null, "Dupont")).thenReturn(spec);
        Driver driver = Driver.builder().id(id).build();
        when(drivers.findAll(any(Specification.class), any(Pageable.class))).thenReturn((Page) new PageImpl<>(List.of(driver)));

        assertEquals(List.of(id), service.matchingIds("Dupont"));
    }

    @Test
    void resolvesACarNumberToEveryDriverWhoEverHadThatVehicle() {
        Specification<Driver> noNameMatch = (root, query, cb) -> cb.disjunction();
        when(filters.spec(null, null, null, "V-020")).thenReturn(noNameMatch);
        when(drivers.findAll(any(Specification.class), any(Pageable.class))).thenReturn((Page) new PageImpl<>(List.of()));
        UUID vehicleId = UUID.randomUUID();
        when(vehicleQueryService.matchingIds("V-020")).thenReturn(List.of(vehicleId));
        UUID pastDriver = UUID.randomUUID();
        UUID currentDriver = UUID.randomUUID();
        when(assignments.findAllByVehicleIdIn(List.of(vehicleId))).thenReturn(List.of(
                VehicleAssignment.builder().driverId(pastDriver).vehicleId(vehicleId).build(),
                VehicleAssignment.builder().driverId(currentDriver).vehicleId(vehicleId).build()));

        assertEquals(Set.of(pastDriver, currentDriver), Set.copyOf(service.matchingIds("V-020")));
    }
}

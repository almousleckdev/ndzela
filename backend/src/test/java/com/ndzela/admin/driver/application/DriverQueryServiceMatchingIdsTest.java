package com.ndzela.admin.driver.application;

import com.ndzela.admin.driver.domain.Driver;
import com.ndzela.admin.driver.domain.DriverRepository;
import com.ndzela.admin.driver.domain.VehicleAssignmentRepository;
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

    private DriverQueryService service;

    @BeforeEach
    void setUp() {
        service = new DriverQueryService(drivers, assignments, leaveService, contractService, filters, vehicleService);
    }

    @Test
    void returnsNoIdsForABlankQueryWithoutTouchingTheDatabase() {
        assertTrue(service.matchingIds("  ").isEmpty());
        verifyNoInteractions(drivers, filters);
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
}

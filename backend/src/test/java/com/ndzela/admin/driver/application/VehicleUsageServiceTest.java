package com.ndzela.admin.driver.application;

import com.ndzela.admin.driver.domain.VehicleAssignment;
import com.ndzela.admin.driver.domain.VehicleAssignmentRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class VehicleUsageServiceTest {
    @Mock
    private VehicleAssignmentRepository assignments;

    private VehicleUsageService service;
    private UUID vehicleId;

    @BeforeEach
    void setUp() {
        service = new VehicleUsageService(assignments);
        vehicleId = UUID.randomUUID();
    }

    private static VehicleAssignment ended(UUID driverId, UUID vehicleId, String assignedAt, String endedAt) {
        return VehicleAssignment.builder().id(UUID.randomUUID()).driverId(driverId).vehicleId(vehicleId)
                .assignedAt(OffsetDateTime.of(java.time.LocalDate.parse(assignedAt).atStartOfDay(), ZoneOffset.UTC))
                .endedAt(OffsetDateTime.of(java.time.LocalDate.parse(endedAt).atStartOfDay(), ZoneOffset.UTC))
                .endReason("test").build();
    }

    @Test
    void returnsZeroForAVehicleWithNoEndedAssignment() {
        when(assignments.findAllByVehicleIdAndEndedAtIsNotNull(vehicleId)).thenReturn(List.of());

        assertEquals(0, service.usedDaysOf(vehicleId));
    }

    @Test
    void sumsBillableDaysAcrossSeveralPastDriversOfTheSameVehicle() {
        // Mon 2026-01-05..Sat 2026-01-17: Mon-Sat x2 weeks = 12 days minus... count explicitly below.
        VehicleAssignment first = ended(UUID.randomUUID(), vehicleId, "2026-01-05", "2026-01-17");
        VehicleAssignment second = ended(UUID.randomUUID(), vehicleId, "2026-02-02", "2026-02-07");
        when(assignments.findAllByVehicleIdAndEndedAtIsNotNull(vehicleId)).thenReturn(List.of(first, second));

        // 2026-01-05 (Mon) .. 2026-01-17 (Sat) inclusive = 13 calendar days, 2 Sundays (01-11, 01-18 excluded as out of range) -> 1 Sunday (01-11) excluded = 12 billable days
        // 2026-02-02 (Mon) .. 2026-02-07 (Sat) inclusive = 6 calendar days, 0 Sundays -> 6 billable days
        assertEquals(12 + 6, service.usedDaysOf(vehicleId));
    }

    @Test
    void ignoresTheOpenAssignmentStillInProgress() {
        // The repository query itself only returns ended assignments (endedAt is not null), so an
        // open one for the current driver is never part of what this service sums.
        VehicleAssignment pastOnly = ended(UUID.randomUUID(), vehicleId, "2026-01-05", "2026-01-11");
        when(assignments.findAllByVehicleIdAndEndedAtIsNotNull(vehicleId)).thenReturn(List.of(pastOnly));

        // 2026-01-05 (Mon) .. 2026-01-11 (Sun) inclusive = 7 calendar days, 1 Sunday -> 6 billable days
        assertEquals(6, service.usedDaysOf(vehicleId));
    }

    @Test
    void capsAtTwelveHundredAndFortyEightEvenWithMoreHistoryThanThat() {
        // Roughly 6 years of continuous Mon-Sat service, far more than 1248 billable days.
        VehicleAssignment long1 = ended(UUID.randomUUID(), vehicleId, "2020-01-06", "2026-01-01");
        when(assignments.findAllByVehicleIdAndEndedAtIsNotNull(vehicleId)).thenReturn(List.of(long1));

        assertEquals(1248, service.usedDaysOf(vehicleId));
    }

    @Test
    void neverCountsAnotherVehiclesAssignment() {
        service.usedDaysOf(vehicleId);

        verify(assignments).findAllByVehicleIdAndEndedAtIsNotNull(vehicleId);
    }
}

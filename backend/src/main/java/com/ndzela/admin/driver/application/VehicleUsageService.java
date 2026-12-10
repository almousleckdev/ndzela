package com.ndzela.admin.driver.application;

import com.ndzela.admin.contract.domain.BillingCalendar;
import com.ndzela.admin.driver.domain.VehicleAssignment;
import com.ndzela.admin.driver.domain.VehicleAssignmentRepository;
import com.ndzela.admin.vehicle.application.VehicleService;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

// How many billable days a vehicle has already been in service for, across every past driver,
// so a brand-new contract on it can carry that over instead of always starting fresh.
@Service
@RequiredArgsConstructor
public class VehicleUsageService {
    private final VehicleAssignmentRepository assignments;
    private final VehicleService vehicleService;

    @Transactional(readOnly = true)
    public int usedDaysOf(UUID vehicleId) {
        vehicleService.get(vehicleId); // 404s for a vehicle the caller's tenant cannot see
        int total = 0;
        for (VehicleAssignment assignment : assignments.findAllByVehicleIdAndEndedAtIsNotNull(vehicleId)) {
            total += BillingCalendar.billableDaysBetween(assignment.getAssignedAt().toLocalDate(), assignment.getEndedAt().toLocalDate(), true);
        }
        return Math.min(total, BillingCalendar.CONTRACT_DAYS);
    }
}

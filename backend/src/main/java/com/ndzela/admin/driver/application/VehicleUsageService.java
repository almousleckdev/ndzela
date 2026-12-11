package com.ndzela.admin.driver.application;

import com.ndzela.admin.contract.domain.BillingCalendar;
import com.ndzela.admin.driver.domain.VehicleAssignment;
import com.ndzela.admin.driver.domain.VehicleAssignmentRepository;
import com.ndzela.admin.vehicle.application.VehicleService;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;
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
        // Collected as a set of calendar days, not summed per assignment: an unassign followed by a
        // same-day reassignment (e.g. a quick accident fix) ends one row and opens another sharing
        // that boundary day, and summing billableDaysBetween per row would bill it twice.
        Set<LocalDate> servicedDays = new HashSet<>();
        for (VehicleAssignment assignment : assignments.findAllByVehicleIdAndEndedAtIsNotNull(vehicleId)) {
            for (LocalDate day = assignment.getAssignedAt().toLocalDate(); !day.isAfter(assignment.getEndedAt().toLocalDate()); day = day.plusDays(1)) {
                servicedDays.add(day);
            }
        }
        long billable = servicedDays.stream().filter(day -> day.getDayOfWeek() != DayOfWeek.SUNDAY).count();
        return (int) Math.min(billable, BillingCalendar.CONTRACT_DAYS);
    }
}

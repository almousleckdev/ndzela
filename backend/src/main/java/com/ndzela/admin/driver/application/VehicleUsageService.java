package com.ndzela.admin.driver.application;

import com.ndzela.admin.contract.api.dto.ContractResponse;
import com.ndzela.admin.contract.application.ContractService;
import com.ndzela.admin.contract.domain.BillingCalendar;
import com.ndzela.admin.contract.domain.ContractStatus;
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
    private final ContractService contractService;

    @Transactional(readOnly = true)
    public int usedDaysOf(UUID vehicleId) {
        vehicleService.get(vehicleId); // 404s for a vehicle the caller's tenant cannot see
        // Collected as a set of calendar days, not summed per span: an unassign followed by a
        // same-day reassignment (e.g. a quick accident fix) ends one row and opens another sharing
        // that boundary day, and a contract's own dates usually duplicate its own assignment's
        // dates exactly - summing either case per row would bill the overlap twice.
        Set<LocalDate> servicedDays = new HashSet<>();
        for (VehicleAssignment assignment : assignments.findAllByVehicleIdAndEndedAtIsNotNull(vehicleId)) {
            addDays(servicedDays, assignment.getAssignedAt().toLocalDate(), assignment.getEndedAt().toLocalDate());
        }
        // Belt and suspenders: a past contract's own dates count too, even with no matching
        // vehicle_assignments row. A contract written straight into the database instead of through
        // the normal assign/change flow (the legacy-archive import, or any inactive/archived driver
        // profile handled the same way) never gets one, and without this fallback a car it served
        // would silently look brand new to its next real driver, exactly as happened on V-018.
        for (ContractResponse contract : contractService.ofVehicle(vehicleId)) {
            if (contract.status() != ContractStatus.ACTIVE && contract.endedAt() != null) {
                addDays(servicedDays, contract.startDate(), contract.endedAt().toLocalDate());
            }
        }
        long billable = servicedDays.stream().filter(day -> day.getDayOfWeek() != DayOfWeek.SUNDAY).count();
        return (int) Math.min(billable, BillingCalendar.CONTRACT_DAYS);
    }

    private static void addDays(Set<LocalDate> days, LocalDate from, LocalDate toInclusive) {
        for (LocalDate day = from; !day.isAfter(toInclusive); day = day.plusDays(1)) {
            days.add(day);
        }
    }
}

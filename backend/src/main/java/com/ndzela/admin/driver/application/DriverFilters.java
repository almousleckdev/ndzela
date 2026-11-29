package com.ndzela.admin.driver.application;

import com.ndzela.admin.driver.domain.ArrearsLevel;
import com.ndzela.admin.driver.domain.Driver;
import com.ndzela.admin.driver.domain.DriverStatus;

import lombok.RequiredArgsConstructor;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;

import java.util.Locale;

// The drivers list filters, shared by the table and the export.
@Component
@RequiredArgsConstructor
class DriverFilters {
    private final DriverLeaveService leaveService;
    private final com.ndzela.admin.country.application.DayRanges dayRanges;
    private final RescheduledDrivers rescheduledDrivers;

    // CURRENT: riders still working, FORMER: the inactive (paused) ones, shown as "Inactifs", ARCHIVED: the ones who resigned, RESCHEDULED: the ones with pushed rent days, anything else: everyone
    Specification<Driver> scope(String scope) {
        if ("RESCHEDULED".equals(scope)) {
            return rescheduled();
        }
        if ("CURRENT".equals(scope)) {
            return (root, query, cb) -> cb.not(root.get("status").in(DriverStatus.INACTIVE, DriverStatus.ARCHIVED));
        }
        if ("ARCHIVED".equals(scope)) {
            return (root, query, cb) -> cb.equal(root.get("status"), DriverStatus.ARCHIVED);
        }
        return "FORMER".equals(scope) ? (root, query, cb) -> cb.equal(root.get("status"), DriverStatus.INACTIVE) : (root, query, cb) -> cb.conjunction();
    }

    Specification<Driver> rescheduled() {
        var ids = rescheduledDrivers.ids();
        return (root, query, cb) -> ids.isEmpty() ? cb.disjunction() : root.get("id").in(ids);
    }

    Specification<Driver> spec(DriverStatus status, Boolean onLeave, Boolean late, String q) {
        return spec(status, onLeave, late, q, null, null);
    }

    Specification<Driver> spec(DriverStatus status, Boolean onLeave, Boolean late, String q, java.time.LocalDate from, java.time.LocalDate to) {
        Specification<Driver> spec = dayRanges.within("createdAt", from, to);
        if (status != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("status"), status));
        }
        if (onLeave != null) {
            spec = spec.and(leaveService.onLeaveToday(onLeave));
        }
        if (late != null) {
            spec = spec.and((root, query, cb) -> late ? cb.notEqual(root.get("arrearsLevel"), ArrearsLevel.NONE) : cb.equal(root.get("arrearsLevel"), ArrearsLevel.NONE));
        }
        if (q != null && !q.isBlank()) {
            String pattern = "%" + q.trim().toLowerCase(Locale.ROOT).replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
            spec = spec.and((root, query, cb) -> cb.or(
                    cb.like(cb.lower(root.get("lastName")), pattern, '\\'),
                    cb.like(cb.lower(root.get("firstName")), pattern, '\\'),
                    cb.like(cb.lower(root.get("email")), pattern, '\\'),
                    cb.like(root.get("phonePrimary"), pattern, '\\'),
                    cb.like(cb.lower(root.get("idNumber")), pattern, '\\')));
        }
        return spec;
    }
}

package com.ndzela.admin.payment.api;

import com.ndzela.admin.payment.api.dto.RescheduledDayCountResponse;
import com.ndzela.admin.payment.application.RescheduledDaysService;

import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

// One call for a page of the drivers list: who has rent days pushed to the end of the active contract
@RestController
@RequiredArgsConstructor
public class RescheduledDayCountsController {
    static final int MAX_DRIVERS = 200;

    private final RescheduledDaysService service;

    @GetMapping("/api/v1/payments/rescheduled-days/counts")
    @PreAuthorize("hasAnyAuthority('payments:read', 'payments:reschedule_days')")
    public List<RescheduledDayCountResponse> counts(@RequestParam @Size(max = MAX_DRIVERS) List<UUID> driverIds) {
        return service.counts(driverIds);
    }
}

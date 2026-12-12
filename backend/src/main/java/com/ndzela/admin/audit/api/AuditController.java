package com.ndzela.admin.audit.api;

import com.ndzela.admin.audit.api.dto.AuditLogResponse;
import com.ndzela.admin.audit.api.dto.PageViewRequest;
import com.ndzela.admin.audit.application.AuditExportService;
import com.ndzela.admin.audit.application.AuditQueryService;
import com.ndzela.admin.audit.application.AuditService;
import com.ndzela.admin.common.export.ExportFormat;
import com.ndzela.admin.common.web.dto.PageResponse;
import com.ndzela.admin.tenant.TenantHolder;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/v1/audit")
@RequiredArgsConstructor
public class AuditController {
    private final AuditQueryService audit;
    private final AuditExportService exports;
    private final AuditService auditService;

    @GetMapping
    @PreAuthorize("hasAuthority('audit:read')")
    public PageResponse<AuditLogResponse> search(
            @RequestParam(required = false) String action,
            @RequestParam(required = false) String actor,
            @RequestParam(required = false) String targetType,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) String sort,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String actorType,
            @RequestParam(required = false) String targetId,
            @RequestParam(required = false) String driverQuery) {
        return audit.search(action, actor, targetType, from, to, sort, page, size, actorType, targetId, driverQuery);
    }

    @GetMapping("/export")
    @PreAuthorize("hasAuthority('audit:export')")
    public ResponseEntity<byte[]> export(
            @RequestParam(required = false) String action,
            @RequestParam(required = false) String actor,
            @RequestParam(required = false) String targetType,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "XLSX") ExportFormat format,
            @RequestParam(required = false) String actorType,
            @RequestParam(required = false) String targetId) {
        return exports.export(action, actor, targetType, from, to, format, actorType, targetId).response();
    }

    @PostMapping("/page-views")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void recordPageView(@Valid @RequestBody PageViewRequest request) {
        auditService.recordPageView(request.page(), TenantHolder.current().countryId());
    }
}

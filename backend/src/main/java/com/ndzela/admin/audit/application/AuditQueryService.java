package com.ndzela.admin.audit.application;

import com.ndzela.admin.audit.api.dto.AuditLogResponse;
import com.ndzela.admin.audit.domain.AuditLog;
import com.ndzela.admin.audit.domain.AuditLogRepository;
import com.ndzela.admin.common.web.dto.PageResponse;
import com.ndzela.admin.common.web.SortParam;
import com.ndzela.admin.driver.application.DriverQueryService;
import com.ndzela.admin.tenant.model.TenantContext;
import com.ndzela.admin.tenant.TenantHolder;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AuditQueryService {
    private static final int MAX_PAGE_SIZE = 100;
    // Same cap as every other export (drivers, vehicles, payments, charging).
    static final int MAX_EXPORT_ROWS = 10_000;
    private static final Map<String, String> SORTS = Map.of("createdAt", "createdAt", "actor", "actor", "action", "action", "result", "result", "target", "target");

    private final AuditLogRepository logs;
    private final DriverQueryService drivers;

    @Transactional(readOnly = true)
    public PageResponse<AuditLogResponse> search(String action, String actor, String targetType, LocalDate from, LocalDate to, String sort, int page, int size,
                                                  String actorType, String targetId, String driverQuery) {
        Specification<AuditLog> spec = spec(action, actor, targetType, from, to).and(actorTypeAndDriverSpec(actorType, targetId, driverQuery));
        var pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE), SortParam.parse(sort, SORTS, Sort.by(Sort.Direction.DESC, "createdAt", "id")));
        return PageResponse.from(logs.findAll(spec, pageable), AuditLogResponse::from);
    }

    @Transactional(readOnly = true)
    List<AuditLog> forExport(String action, String actor, String targetType, LocalDate from, LocalDate to, String actorType, String targetId) {
        Specification<AuditLog> spec = spec(action, actor, targetType, from, to).and(actorTypeAndDriverSpec(actorType, targetId, null));
        var pageable = PageRequest.of(0, MAX_EXPORT_ROWS, Sort.by(Sort.Direction.DESC, "createdAt", "id"));
        return logs.findAll(spec, pageable).getContent();
    }

    private static Specification<AuditLog> spec(String action, String actor, String targetType, LocalDate from, LocalDate to) {
        Specification<AuditLog> spec = scope(TenantHolder.current());
        if (hasText(action)) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("action"), action.trim()));
        }
        if (hasText(targetType)) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("targetType"), targetType.trim()));
        }
        if (hasText(actor)) {
            String pattern = "%" + actor.trim().toLowerCase(Locale.ROOT).replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
            spec = spec.and((root, query, cb) -> cb.like(cb.lower(root.get("actor")), pattern, '\\'));
        }
        if (from != null) {
            var start = from.atStartOfDay(ZoneOffset.UTC).toOffsetDateTime();
            spec = spec.and((root, query, cb) -> cb.greaterThanOrEqualTo(root.get("createdAt"), start));
        }
        if (to != null) {
            var end = to.plusDays(1).atStartOfDay(ZoneOffset.UTC).toOffsetDateTime();
            spec = spec.and((root, query, cb) -> cb.lessThan(root.get("createdAt"), end));
        }
        return spec;
    }

    // targetId is exact (one driver's own profile tab); driverQuery is free text (the Chauffeurs tab's
    // name/phone/email search) and is resolved through the driver module's own public service, never
    // its repository, per this codebase's module-boundary rule.
    private Specification<AuditLog> actorTypeAndDriverSpec(String actorType, String targetId, String driverQuery) {
        Specification<AuditLog> spec = (root, query, cb) -> cb.conjunction();
        if (hasText(actorType)) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("actorType"), actorType.trim()));
        }
        if (hasText(targetId)) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("targetId"), targetId.trim()));
        }
        if (hasText(driverQuery)) {
            List<String> ids = drivers.matchingIds(driverQuery.trim()).stream().map(Object::toString).toList();
            spec = spec.and(ids.isEmpty() ? (root, query, cb) -> cb.disjunction() : (root, query, cb) -> root.get("targetId").in(ids));
        }
        return spec;
    }

    private static Specification<AuditLog> scope(TenantContext context) {
        return switch (context.mode()) {
            case ALL -> (root, query, cb) -> cb.conjunction();
            case COUNTRY -> (root, query, cb) -> cb.equal(root.get("country").get("id"), context.countryId());
            case NONE -> (root, query, cb) -> cb.disjunction();
        };
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}

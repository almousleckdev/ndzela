package com.ndzela.admin.audit.application;

import com.ndzela.admin.audit.domain.AuditLog;
import com.ndzela.admin.audit.domain.AuditLogRepository;
import com.ndzela.admin.audit.domain.AuditedPage;
import com.ndzela.admin.common.web.ClientAddress;
import com.ndzela.admin.common.web.RequestCorrelationFilter;
import com.ndzela.admin.country.domain.CountryRepository;

import lombok.RequiredArgsConstructor;
import org.slf4j.MDC;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

// Writes the append-only audit trail.
@Service
@RequiredArgsConstructor
public class AuditService {
    private static final String SUCCESS = "SUCCESS";
    private static final String FAILURE = "FAILURE";
    private static final String PAGE_VIEWED = "PAGE_VIEWED";
    private static final Duration PAGE_VIEW_WINDOW = Duration.ofMinutes(2);

    private final AuditLogRepository logs;
    private final CountryRepository countries;

    @Transactional
    public void record(String action, String targetType, String targetId, String targetLabel, UUID countryId, String details) {
        save(currentActor(), "STAFF", action, targetType, targetId, targetLabel, countryId, SUCCESS, null, details);
    }

    @Transactional
    public void recordPageView(AuditedPage page, UUID countryId) {
        recordPageView(page, countryId, Instant.now());
    }

    @Transactional
    void recordPageView(AuditedPage page, UUID countryId, Instant now) {
        String actor = currentActor();
        boolean recent = logs.findFirstByActorAndActionAndTargetOrderByCreatedAtDesc(actor, PAGE_VIEWED, page.label())
                .map(last -> !last.getCreatedAt().toInstant().isBefore(now.minus(PAGE_VIEW_WINDOW)))
                .orElse(false);
        if (!recent) {
            save(actor, "STAFF", PAGE_VIEWED, "PAGE", null, page.label(), countryId, SUCCESS, null, null);
        }
    }

    // Records a sign-in outcome in its own transaction, so a failed request still leaves its record.
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordSignIn(String email, boolean success, UUID countryId, String reason) {
        save(email, "STAFF", success ? "LOGIN_SUCCESS" : "LOGIN_FAILED", "USER", null, email, countryId, success ? SUCCESS : FAILURE, reason, null);
    }

    // Logout has no authenticated principal in the security context by the time the refresh cookie is
    // read, so the actor is passed explicitly - the same reason recordSignIn takes it as a parameter.
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordLogout(String email, UUID countryId) {
        save(email, "STAFF", "LOGOUT", "USER", null, email, countryId, SUCCESS, null, null);
    }

    // Driver sign-in, like the staff one, is recorded in its own transaction so a failed attempt still
    // leaves its record; driverId is null when the typed identifier matches no account at all.
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordDriverSignIn(UUID driverId, String driverName, boolean success, UUID countryId, String reason) {
        save(driverName, "DRIVER", success ? "DRIVER_LOGIN_SUCCESS" : "DRIVER_LOGIN_FAILED", "DRIVER",
                driverId == null ? null : driverId.toString(), driverName, countryId, success ? SUCCESS : FAILURE, reason, null);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordDriverLogout(UUID driverId, String driverName, UUID countryId) {
        save(driverName, "DRIVER", "DRIVER_LOGOUT", "DRIVER", driverId.toString(), driverName, countryId, SUCCESS, null, null);
    }

    // The lockout itself is a consequence of the driver's own repeated failures, not a staff action.
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordDriverLockout(UUID driverId, String driverName, UUID countryId, int failedAttempts) {
        save(driverName, "DRIVER", "DRIVER_LOGIN_LOCKED", "DRIVER", driverId.toString(), driverName, countryId, FAILURE, "failed attempts: " + failedAttempts, null);
    }

    // Joins the caller's own transaction (default propagation): a payment outcome recorded here should
    // roll back with it, unlike a sign-in which must survive the request that reports it failing.
    @Transactional
    public void recordDriverPayment(UUID driverId, String driverName, UUID countryId, String action, String reference, boolean success, String reason) {
        save(driverName, "DRIVER", action, "DRIVER", driverId.toString(), reference, countryId, success ? SUCCESS : FAILURE, reason, null);
    }

    private void save(String actor, String actorType, String action, String targetType, String targetId, String targetLabel, UUID countryId,
                      String result, String reason, String details) {
        logs.save(AuditLog.builder()
                .actor(actor)
                .actorType(actorType)
                .actorName(currentActorName())
                .action(action)
                .targetType(targetType)
                .targetId(targetId)
                .target(targetLabel)
                .result(result)
                .reason(reason)
                .details(details)
                .requestId(MDC.get(RequestCorrelationFilter.REQUEST_ID_MDC_KEY))
                .ipAddress(ClientAddress.current())
                .country(countryId == null ? null : countries.getReferenceById(countryId))
                .build());
    }

    private static String currentActor() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        // Spring marks its own AnonymousAuthenticationToken authenticated=true, so isAuthenticated() alone
        // can't tell "nobody signed in" from "a real principal" - without this check its name
        // ("anonymousUser") would be recorded as the actor instead of falling back to "system".
        boolean signedIn = authentication != null && authentication.isAuthenticated() && !(authentication instanceof AnonymousAuthenticationToken);
        return signedIn ? authentication.getName() : "system";
    }

    private static String currentActorName() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (!(authentication != null && authentication.getPrincipal() instanceof com.ndzela.admin.security.SecurityUser principal)) {
            return null;
        }
        String first = principal.getUser().getFirstName();
        String last = principal.getUser().getLastName();
        return (first == null || first.isBlank() || last == null || last.isBlank()) ? null : first + " " + last;
    }
}

package com.ndzela.admin.audit.application;

import com.ndzela.admin.audit.domain.AuditLog;
import com.ndzela.admin.audit.domain.AuditLogRepository;
import com.ndzela.admin.audit.domain.AuditedPage;
import com.ndzela.admin.country.domain.CountryRepository;
import com.ndzela.admin.security.SecurityUser;
import com.ndzela.admin.user.domain.User;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.Set;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuditServiceTest {
    @Mock
    private AuditLogRepository logs;
    @Mock
    private CountryRepository countries;

    private AuditService service;

    @BeforeEach
    void signIn() {
        service = new AuditService(logs, countries);
        User user = User.builder().email("staff@ndzela.test").roles(Set.of()).build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(new SecurityUser(user), null, Set.of()));
    }

    @AfterEach
    void signOut() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void recordsAsSystemRatherThanAnonymousUserWhenNoOneIsSignedIn() {
        SecurityContextHolder.getContext().setAuthentication(
                new AnonymousAuthenticationToken("key", "anonymousUser", java.util.List.of(new SimpleGrantedAuthority("ROLE_ANONYMOUS"))));

        service.record("DRIVER_CREATED", "DRIVER", "d1", "Jean Dupont", null, null);

        verify(logs).save(argThat(saved -> saved.getActor().equals("system")));
    }

    @Test
    void recordsAFreshPageView() {
        when(logs.findFirstByActorAndActionAndTargetOrderByCreatedAtDesc("staff@ndzela.test", "PAGE_VIEWED", "Chauffeurs"))
                .thenReturn(Optional.empty());

        service.recordPageView(AuditedPage.DRIVERS, null, Instant.parse("2026-12-11T10:00:00Z"));

        verify(logs).save(argThat(saved -> saved.getAction().equals("PAGE_VIEWED") && saved.getTarget().equals("Chauffeurs")
                && saved.getTargetType().equals("PAGE")));
    }

    @Test
    void skipsADuplicateWithinTheWindow() {
        AuditLog previous = AuditLog.builder().createdAt(OffsetDateTime.parse("2026-12-11T09:59:00Z")).build();
        when(logs.findFirstByActorAndActionAndTargetOrderByCreatedAtDesc("staff@ndzela.test", "PAGE_VIEWED", "Chauffeurs"))
                .thenReturn(Optional.of(previous));

        service.recordPageView(AuditedPage.DRIVERS, null, Instant.parse("2026-12-11T10:00:00Z"));

        verify(logs, never()).save(any());
    }

    @Test
    void recordsANewVisitAfterTheWindowElapses() {
        AuditLog previous = AuditLog.builder().createdAt(OffsetDateTime.parse("2026-12-11T09:57:00Z")).build();
        when(logs.findFirstByActorAndActionAndTargetOrderByCreatedAtDesc("staff@ndzela.test", "PAGE_VIEWED", "Chauffeurs"))
                .thenReturn(Optional.of(previous));

        service.recordPageView(AuditedPage.DRIVERS, null, Instant.parse("2026-12-11T10:00:00Z"));

        verify(logs).save(any());
    }
}

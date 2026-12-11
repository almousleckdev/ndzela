package com.ndzela.admin.user;

import com.ndzela.admin.support.AbstractIntegrationTest;
import com.ndzela.admin.user.domain.Permission;

import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

class PermissionSeedingTest extends AbstractIntegrationTest {
    private Set<String> permissionsOf(String roleName) {
        return roles.findByName(roleName).orElseThrow().getPermissions().stream().map(Permission::getName).collect(Collectors.toSet());
    }

    // V84 narrowed audit access to SUPER_ADMIN only; V86 restored it to ADMIN as well (2026-12-11).
    @Test
    void adminHasAuditPermissions() {
        assertThat(permissionsOf("ADMIN")).contains("audit:read", "audit:export");
    }

    @Test
    void superAdminStillHasAuditPermissions() {
        assertThat(permissionsOf("SUPER_ADMIN")).contains("audit:read", "audit:export");
    }

    @Test
    void everySeededRoleHasDashboardRead() {
        for (String role : new String[] {"SUPER_ADMIN", "ADMIN", "GESTIONNAIRE", "COMPTABLE", "CAISSIER", "VIEWER"}) {
            assertThat(permissionsOf(role)).as(role).contains("dashboard:read");
        }
    }

    @Test
    void everyRoleWithPaymentsReadAlsoHasArrearsRead() {
        for (String role : new String[] {"SUPER_ADMIN", "ADMIN", "GESTIONNAIRE", "COMPTABLE", "CAISSIER", "VIEWER"}) {
            Set<String> permissions = permissionsOf(role);
            if (permissions.contains("payments:read")) {
                assertThat(permissions).as(role).contains("arrears:read");
            }
        }
    }

}

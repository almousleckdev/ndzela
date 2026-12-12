package com.ndzela.admin.audit;

import com.ndzela.admin.audit.application.AuditService;
import com.ndzela.admin.support.AbstractIntegrationTest;
import com.ndzela.admin.user.domain.User;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class AuditApiTest extends AbstractIntegrationTest {
    @Autowired private AuditService audit;

    private User gabonAdmin;
    private User maliAdmin;
    private User root;
    private UUID driverId;

    @BeforeEach
    void data() {
        gabonAdmin = staff("ga.admin@ndzela.test", "GA", "ADMIN");
        maliAdmin = staff("ml.admin@ndzela.test", "ML", "ADMIN");
        root = staff("root@ndzela.test", null, "SUPER_ADMIN");
        audit.record("VEHICLE_CREATED", "VEHICLE", "1", "V-001", country("GA").getId(), "a");
        audit.record("VEHICLE_UPDATED", "VEHICLE", "1", "V-001", country("GA").getId(), "b");
        audit.record("DRIVER_CREATED", "DRIVER", "2", "Jean", country("GA").getId(), "c");
        audit.record("VEHICLE_CREATED", "VEHICLE", "3", "V-900", country("ML").getId(), "d");
        audit.record("ROLE_CREATED", "ROLE", "4", "AUDITEUR", null, "e");
        driverId = UUID.randomUUID();
        audit.recordDriverSignIn(driverId, "Dupont Jean", true, country("GA").getId(), null);
    }

    private ResultActions list(User as, String query) throws Exception {
        return list(get("/api/v1/audit" + query), as);
    }

    private ResultActions list(MockHttpServletRequestBuilder request, User as) throws Exception {
        return mvc.perform(request.header("Authorization", bearer(as)));
    }

    @Test
    void countryStaffSeeOnlyTheirCountry() throws Exception {
        list(gabonAdmin, "").andExpect(status().isOk()).andExpect(jsonPath("$.total").value(4))
                .andExpect(jsonPath("$.items[*].action").value(containsInAnyOrder("VEHICLE_CREATED", "VEHICLE_UPDATED", "DRIVER_CREATED", "DRIVER_LOGIN_SUCCESS")));
        list(maliAdmin, "").andExpect(jsonPath("$.total").value(1)).andExpect(jsonPath("$.items[0].target").value("V-900"));
    }

    @Test
    void theGlobalSuperAdminSeesEverythingOrOneCountry() throws Exception {
        list(root, "").andExpect(jsonPath("$.total").value(6));
        list(get("/api/v1/audit").header("X-Country", "GA"), root).andExpect(jsonPath("$.total").value(4));
    }

    @Test
    void filtersNarrowTheResult() throws Exception {
        list(root, "?action=VEHICLE_CREATED").andExpect(jsonPath("$.total").value(2));
        list(root, "?targetType=DRIVER").andExpect(jsonPath("$.total").value(2));
        list(root, "?actor=nobody").andExpect(jsonPath("$.total").value(0));
        list(root, "?from=2999-01-01").andExpect(jsonPath("$.total").value(0));
        list(root, "?to=2000-01-01").andExpect(jsonPath("$.total").value(0));
    }

    @Test
    void actorTypeSeparatesStaffFromDriverEntries() throws Exception {
        list(root, "?actorType=DRIVER").andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.items[0].action").value("DRIVER_LOGIN_SUCCESS"));
        list(root, "?actorType=STAFF").andExpect(jsonPath("$.total").value(5));
    }

    @Test
    void targetIdNarrowsToOneDriversOwnEntries() throws Exception {
        list(root, "?targetId=" + driverId).andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.items[0].action").value("DRIVER_LOGIN_SUCCESS"));
    }

    @Test
    void resultsArePagedNewestFirst() throws Exception {
        list(root, "?size=2&page=0").andExpect(jsonPath("$.items.length()").value(2)).andExpect(jsonPath("$.total").value(6))
                .andExpect(jsonPath("$.page").value(0)).andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.items[0].action").value("DRIVER_LOGIN_SUCCESS"));
        list(root, "?size=2&page=2").andExpect(jsonPath("$.items.length()").value(2));
        list(root, "?size=1000").andExpect(jsonPath("$.size").value(100));
    }

    @Test
    void requiresTheAuditReadPermission() throws Exception {
        list(staff("ga.viewer@ndzela.test", "GA", "VIEWER"), "").andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/audit")).andExpect(status().isUnauthorized());
    }

    @Test
    void theResponseIncludesTheRequestIpAddressAndCorrelationId() throws Exception {
        mvc.perform(post("/api/v1/audit/page-views").header("Authorization", bearer(gabonAdmin))
                .contentType(org.springframework.http.MediaType.APPLICATION_JSON).content("{\"page\":\"DRIVERS\"}"))
                .andExpect(status().isNoContent());

        list(gabonAdmin, "?action=PAGE_VIEWED").andExpect(jsonPath("$.items[0].ipAddress").isNotEmpty())
                .andExpect(jsonPath("$.items[0].requestId").isNotEmpty());
    }
}

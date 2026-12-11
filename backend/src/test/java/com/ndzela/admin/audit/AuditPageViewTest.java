package com.ndzela.admin.audit;

import com.ndzela.admin.support.AbstractIntegrationTest;
import com.ndzela.admin.user.domain.User;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuditPageViewTest extends AbstractIntegrationTest {
    private User gabonAdmin;
    private User gabonViewer;

    @BeforeEach
    void people() {
        gabonAdmin = staff("ga.admin2@ndzela.test", "GA", "ADMIN");
        gabonViewer = staff("ga.viewer2@ndzela.test", "GA", "VIEWER");
    }

    @Test
    void aPageViewIsRecordedWithTheActorsCountry() throws Exception {
        mvc.perform(post("/api/v1/audit/page-views").header("Authorization", bearer(gabonAdmin))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"page\":\"DRIVERS\"}"))
                .andExpect(status().isNoContent());

        assertEquals("Chauffeurs", jdbc.queryForObject("select target from audit_logs where action = 'PAGE_VIEWED'", String.class));
        assertEquals("GA", jdbc.queryForObject(
                "select c.code from audit_logs a join countries c on c.id = a.country_id where a.action = 'PAGE_VIEWED'", String.class));
    }

    @Test
    void repeatedViewsWithinTheWindowWriteOnlyOneRow() throws Exception {
        for (int i = 0; i < 2; i++) {
            mvc.perform(post("/api/v1/audit/page-views").header("Authorization", bearer(gabonAdmin))
                    .contentType(MediaType.APPLICATION_JSON).content("{\"page\":\"VEHICLES\"}")).andExpect(status().isNoContent());
        }

        assertEquals(1, jdbc.queryForObject("select count(*) from audit_logs where action = 'PAGE_VIEWED' and target = 'Véhicules'", Integer.class));
    }

    @Test
    void twoDifferentActorsOnTheSamePageWithinTheWindowBothGetTheirOwnRow() throws Exception {
        for (User as : List.of(gabonAdmin, gabonViewer)) {
            mvc.perform(post("/api/v1/audit/page-views").header("Authorization", bearer(as))
                    .contentType(MediaType.APPLICATION_JSON).content("{\"page\":\"VEHICLES\"}")).andExpect(status().isNoContent());
        }

        assertEquals(2, jdbc.queryForObject("select count(*) from audit_logs where action = 'PAGE_VIEWED' and target = 'Véhicules'", Integer.class));
    }

    @Test
    void anUnknownPageIsRejected() throws Exception {
        mvc.perform(post("/api/v1/audit/page-views").header("Authorization", bearer(gabonAdmin))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"page\":\"NOPE\"}"))
                .andExpect(status().isBadRequest());

        assertEquals(0, jdbc.queryForObject("select count(*) from audit_logs where action = 'PAGE_VIEWED'", Integer.class));
    }

    @Test
    void anUnauthenticatedRequestIsRejected() throws Exception {
        mvc.perform(post("/api/v1/audit/page-views").contentType(MediaType.APPLICATION_JSON).content("{\"page\":\"DRIVERS\"}"))
                .andExpect(status().isUnauthorized());
    }
}

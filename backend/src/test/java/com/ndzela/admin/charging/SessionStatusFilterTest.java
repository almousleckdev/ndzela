package com.ndzela.admin.charging;

import com.ndzela.admin.infrastructure.zella.ZellaFeedItem;
import com.ndzela.admin.infrastructure.zella.ZellaFeedPage;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

import java.time.OffsetDateTime;
import java.util.List;

import static com.ndzela.admin.support.FakeZellaClient.publicCharge;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

// The list can be narrowed to one state, as the Zella app names it
class SessionStatusFilterTest extends AbstractZellaFeedTest {
    private final String now = OffsetDateTime.now().toString();

    private ZellaFeedItem charge(String transaction, String state, String stoppedAt) {
        return publicCharge(transaction, "CP-001", state, now, stoppedAt, "1.0", 600, now);
    }

    @BeforeEach
    void sessionsInSeveralStates() {
        session("1");
        zella.servePublicFeed("", new ZellaFeedPage(List.of(charge("101", "COMPLETED", now), charge("102", "FAILED", now),
                charge("103", "ABANDONED", now), charge("104", "ACTIVE", null), charge("105", "STOPPING", null)), "p1", false));
        sync();
    }

    private ResultActions filtered(String status) throws Exception {
        return send(get("/api/v1/charging/sessions" + (status == null ? "" : "?status=" + status)), manager);
    }

    @Test
    void everyStateIsListedByDefault() throws Exception {
        filtered(null).andExpect(jsonPath("$.total").value(6));
    }

    @Test
    void aFailedChargeIsNotMixedWithAnInterruptedOne() throws Exception {
        filtered("FAILED").andExpect(jsonPath("$.items[*].transactionId", containsInAnyOrder("102")));
        filtered("ABANDONED").andExpect(jsonPath("$.items[*].transactionId", containsInAnyOrder("103")));
    }

    @Test
    void aStoppingChargeIsNotMixedWithAnActiveOne() throws Exception {
        filtered("STOPPING").andExpect(jsonPath("$.items[*].transactionId", containsInAnyOrder("105")));
        filtered("ACTIVE").andExpect(jsonPath("$.items[*].transactionId", containsInAnyOrder("104")));
    }

    @Test
    void aSessionWithoutAZellaStateIsFilteredOnItsOwnStatus() throws Exception {
        filtered("COMPLETED").andExpect(jsonPath("$.items[*].transactionId", containsInAnyOrder("1", "101")));
    }

    @Test
    void eachRowCarriesTheZellaState() throws Exception {
        filtered("FAILED").andExpect(jsonPath("$.items[0].payment.sessionState").value("FAILED"));
    }
}

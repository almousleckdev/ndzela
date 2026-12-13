package com.ndzela.admin.charging;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Staff clear out a case that turned out to be noise, or that is already dealt with; the Zella side is untouched.
class SuspensionCaseDeleteTest extends AbstractEvidenceTest {
    @Test
    void staffCanDeleteACaseAndItIsAudited() throws Exception {
        serve(evidence("ev-del", "cust-1", null, false, "ref-D"));
        sync();
        String id = send(get("/api/v1/charging/suspension-cases"), admin).andReturn().getResponse().getContentAsString();
        String caseId = com.jayway.jsonpath.JsonPath.read(id, "$.items[0].id");

        send(delete("/api/v1/charging/suspension-cases/" + caseId), manager).andExpect(status().isForbidden());

        send(delete("/api/v1/charging/suspension-cases/" + caseId), admin).andExpect(status().isNoContent());

        send(get("/api/v1/charging/suspension-cases"), admin).andExpect(status().isOk()).andExpect(jsonPath("$.total").value(0));
        assertEquals(1, rows("select count(*) from audit_logs where action = 'SUSPENSION_CASE_DELETED'"));

        send(delete("/api/v1/charging/suspension-cases/" + caseId), admin).andExpect(status().isNotFound());
    }
}

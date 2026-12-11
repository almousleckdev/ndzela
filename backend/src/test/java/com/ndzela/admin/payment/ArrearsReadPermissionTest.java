package com.ndzela.admin.payment;

import com.ndzela.admin.user.domain.User;

import org.junit.jupiter.api.Test;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ArrearsReadPermissionTest extends AbstractPaymentApiTest {
    private User arrearsOnlyStaff(String roleName) throws Exception {
        mvc.perform(post("/api/v1/roles").header("Authorization", bearer(root)).contentType("application/json")
                .content("{\"name\":\"" + roleName + "\",\"permissions\":[\"arrears:read\"]}")).andExpect(status().isCreated());
        return staff("ga." + roleName.toLowerCase() + "@ndzela.test", "GA", roleName);
    }

    @Test
    void arrearsReadAloneSeesArrearsFilters() throws Exception {
        User user = arrearsOnlyStaff("ARREARS_ONLY_SEES");
        for (String filter : new String[] {"LATE", "AWAITING", "YELLOW", "DARK_YELLOW", "RED"}) {
            mvc.perform(get("/api/v1/payments/accounts?filter=" + filter).header("Authorization", bearer(user))).andExpect(status().isOk());
        }
    }

    @Test
    void arrearsReadAloneCannotSeeEverything() throws Exception {
        User user = arrearsOnlyStaff("ARREARS_ONLY_LIMITED");
        mvc.perform(get("/api/v1/payments/accounts").header("Authorization", bearer(user))).andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/payments/accounts?filter=ALL").header("Authorization", bearer(user))).andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/payments/accounts?filter=UP_TO_DATE").header("Authorization", bearer(user))).andExpect(status().isForbidden());
    }

    @Test
    void paymentsReadAloneStillSeesEveryFilter() throws Exception {
        for (String filter : new String[] {"ALL", "UP_TO_DATE", "LATE", "AWAITING", "YELLOW", "DARK_YELLOW", "RED"}) {
            mvc.perform(get("/api/v1/payments/accounts?filter=" + filter).header("Authorization", bearer(accountant))).andExpect(status().isOk());
        }
    }
}

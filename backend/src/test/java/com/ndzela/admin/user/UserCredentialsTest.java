package com.ndzela.admin.user;

import com.ndzela.admin.auth.application.RefreshTokenService;
import com.ndzela.admin.driver.AbstractDriverTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class UserCredentialsTest extends AbstractDriverTest {
    @Autowired
    private RefreshTokenService refreshTokens;

    @Test
    void theSuperAdminSetsATemporaryPasswordAndEveryExistingSessionIsClosed() throws Exception {
        String refreshToken = refreshTokens.issue(manager.getEmail(), "session-x");

        send(post("/api/v1/users/" + manager.getId() + "/password-reset").contentType(MediaType.APPLICATION_JSON).content("{\"password\":\"Tempo1234\"}"), root)
                .andExpect(status().isNoContent());

        assertTrue(encoder.matches("Tempo1234", users.findById(manager.getId()).orElseThrow().getPassword()));
        assertTrue(users.findById(manager.getId()).orElseThrow().isMustChangePassword());
        org.junit.jupiter.api.Assertions.assertThrows(com.ndzela.admin.common.exception.SessionExpiredException.class,
                () -> refreshTokens.rotate(refreshToken));
        assertEquals(1, auditRows("STAFF_PASSWORD_RESET"));
    }

    @Test
    void nobodyElseMaySetAStaffPassword() throws Exception {
        send(post("/api/v1/users/" + manager.getId() + "/password-reset").contentType(MediaType.APPLICATION_JSON).content("{\"password\":\"Tempo1234\"}"), admin)
                .andExpect(status().isForbidden());
    }
}

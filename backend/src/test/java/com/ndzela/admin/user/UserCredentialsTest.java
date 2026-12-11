package com.ndzela.admin.user;

import com.ndzela.admin.auth.application.RefreshTokenService;
import com.ndzela.admin.driver.AbstractDriverTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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

    @Test
    void theNextSignInForcesANewPasswordBeforeAnythingElse() throws Exception {
        String email = "forced-change@ndzela.test";
        var ga = country("GA");
        var user = users.save(com.ndzela.admin.user.domain.User.builder().email(email)
                .password(encoder.encode("Original1234!")).status(com.ndzela.admin.user.domain.UserStatus.ACTIVE)
                .mfaEnabled(false).country(ga).countries(java.util.Set.of(ga))
                .roles(java.util.Set.of(roles.findByName("ADMIN").orElseThrow())).build());

        send(post("/api/v1/users/" + user.getId() + "/password-reset").contentType(MediaType.APPLICATION_JSON).content("{\"password\":\"Tempo1234\"}"), root)
                .andExpect(status().isNoContent());

        String loginBody = mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"Tempo1234\"}")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String challengeToken = com.jayway.jsonpath.JsonPath.read(loginBody, "$.challengeToken");
        assertEquals("PASSWORD_CHANGE_REQUIRED", com.jayway.jsonpath.JsonPath.read(loginBody, "$.nextStep"));

        // The old temporary password no longer works once it's been consumed this way — the next request must move the flow on, not let it be reused.
        String changeBody = mvc.perform(post("/api/v1/auth/password-change").contentType(MediaType.APPLICATION_JSON)
                .content("{\"challengeToken\":\"" + challengeToken + "\",\"newPassword\":\"BrandNew1234!\"}")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertEquals("EMAIL_OTP", com.jayway.jsonpath.JsonPath.read(changeBody, "$.nextStep"));

        assertTrue(encoder.matches("BrandNew1234!", users.findById(user.getId()).orElseThrow().getPassword()));
        assertFalse(users.findById(user.getId()).orElseThrow().isMustChangePassword());

        // The flow continues exactly like a normal login from here: the email code still has to be verified.
        String otp = redis.opsForValue().get("auth:otp:" + email);
        mvc.perform(post("/api/v1/auth/verify-otp").contentType(MediaType.APPLICATION_JSON)
                .content("{\"challengeToken\":\"" + challengeToken + "\",\"otp\":\"" + otp + "\"}")).andExpect(status().isOk());
    }

    @Test
    void aLockedAccountCannotUseAStalePasswordChangeChallengeToKeepGoing() throws Exception {
        String email = "locked-mid-change@ndzela.test";
        var ga = country("GA");
        var user = users.save(com.ndzela.admin.user.domain.User.builder().email(email)
                .password(encoder.encode("Original1234!")).status(com.ndzela.admin.user.domain.UserStatus.ACTIVE)
                .mfaEnabled(false).country(ga).countries(java.util.Set.of(ga))
                .roles(java.util.Set.of(roles.findByName("ADMIN").orElseThrow())).build());

        send(post("/api/v1/users/" + user.getId() + "/password-reset").contentType(MediaType.APPLICATION_JSON).content("{\"password\":\"Tempo1234\"}"), root)
                .andExpect(status().isNoContent());

        String loginBody = mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"Tempo1234\"}")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String challengeToken = com.jayway.jsonpath.JsonPath.read(loginBody, "$.challengeToken");

        // The account gets locked after the challenge token was issued but before it's consumed.
        user = users.findById(user.getId()).orElseThrow();
        user.setStatus(com.ndzela.admin.user.domain.UserStatus.LOCKED);
        users.save(user);

        mvc.perform(post("/api/v1/auth/password-change").contentType(MediaType.APPLICATION_JSON)
                .content("{\"challengeToken\":\"" + challengeToken + "\",\"newPassword\":\"BrandNew1234!\"}")).andExpect(status().isLocked());

        assertTrue(encoder.matches("Tempo1234", users.findById(user.getId()).orElseThrow().getPassword()));
    }
}

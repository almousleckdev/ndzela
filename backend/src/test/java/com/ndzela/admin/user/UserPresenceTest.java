package com.ndzela.admin.user;

import com.ndzela.admin.driver.AbstractDriverTest;
import com.jayway.jsonpath.JsonPath;
import dev.samstevens.totp.code.DefaultCodeGenerator;
import dev.samstevens.totp.time.SystemTimeProvider;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class UserPresenceTest extends AbstractDriverTest {
    @Test
    void aFreshStaffAccountIsOfflineWithNoLastLogin() throws Exception {
        String body = send(get("/api/v1/users"), admin).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        int i = JsonPath.<java.util.List<String>>read(body, "$[*].email").indexOf(admin.getEmail());
        assertFalse((Boolean) JsonPath.read(body, "$[" + i + "].online"));
        assertNull(JsonPath.read(body, "$[" + i + "].lastLoginAt"));
    }

    @Test
    void aFullLoginMarksTheAccountOnlineAndRecordsLastLogin() throws Exception {
        String email = "presence-test@ndzela.test";
        var ga = country("GA");
        var user = users.save(com.ndzela.admin.user.domain.User.builder().email(email)
                .password(encoder.encode(PASSWORD)).status(com.ndzela.admin.user.domain.UserStatus.MFA_SETUP)
                .mfaEnabled(false).country(ga).countries(java.util.Set.of(ga))
                .roles(java.util.Set.of(roles.findByName("ADMIN").orElseThrow())).build());

        String loginBody = mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String challengeToken = JsonPath.read(loginBody, "$.challengeToken");
        String otp = redis.opsForValue().get("auth:otp:" + email);
        mvc.perform(post("/api/v1/auth/verify-otp").contentType(MediaType.APPLICATION_JSON)
                .content("{\"challengeToken\":\"" + challengeToken + "\",\"otp\":\"" + otp + "\"}")).andExpect(status().isOk());
        String setupBody = mvc.perform(post("/api/v1/auth/mfa/setup").contentType(MediaType.APPLICATION_JSON)
                .content("{\"challengeToken\":\"" + challengeToken + "\"}")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String secret = JsonPath.read(setupBody, "$.secret");
        String code = new DefaultCodeGenerator().generate(secret, new SystemTimeProvider().getTime() / 30);
        mvc.perform(post("/api/v1/auth/verify-totp").contentType(MediaType.APPLICATION_JSON)
                .content("{\"challengeToken\":\"" + challengeToken + "\",\"code\":\"" + code + "\"}")).andExpect(status().isOk());

        String body = send(get("/api/v1/users"), admin).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        int i = JsonPath.<java.util.List<String>>read(body, "$[*].email").indexOf(email);
        assertTrue((Boolean) JsonPath.read(body, "$[" + i + "].online"));
        assertNotNull(JsonPath.read(body, "$[" + i + "].lastLoginAt"));
    }
}

package com.ndzela.admin.infrastructure.pvit;

import com.ndzela.admin.config.properties.PvitProperties;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.client.ResponseCreator;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.net.SocketTimeoutException;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.ExpectedCount.once;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

// Whether a failed start can have taken the driver's money: only a certain "no" may close the attempt
class PvitPaymentOutcomeTest {
    private static final String BASE = "https://pvit.test";

    private MockRestServiceServer server;
    private PvitClient client;

    @BeforeEach
    void setup() {
        PvitProperties props = new PvitProperties(BASE, "ACC_TEST", "ACC_MOOV", "pw", "S", "P", "T", "F", "K", "CB1", "NDZELA", "LOYER", "CUSTOMER", null,
                Duration.ofSeconds(5), Duration.ofMinutes(3), Duration.ofMinutes(30), false);
        RestClient.Builder builder = RestClient.builder().baseUrl(BASE);
        server = MockRestServiceServer.bindTo(builder).build();
        RestClient rest = builder.build();
        var mapper = JsonMapper.builder().build();
        client = new PvitClient(rest, new PvitSecretProvider(rest, props, mapper), props, mapper);
    }

    private void expect(String path, ResponseCreator answer) {
        server.expect(once(), requestTo(BASE + path)).andRespond(answer);
    }

    private void keyIsRenewed() {
        expect("/v2/S/renew-secret", withSuccess("{\"secret\":\"sk_test\",\"expires_in\":3600}", MediaType.APPLICATION_JSON));
    }

    private PvitException startFailure() {
        PvitException failure = assertThrows(PvitException.class,
                () -> client.startPayment(new PvitPaymentRequest("NDZ1", BigDecimal.TEN, "AIRTEL_MONEY", "074111111", "Loyer")));
        server.verify();
        return failure;
    }

    @ParameterizedTest
    @ValueSource(ints = {400, 404, 422, 429})
    void aRequestPvitTurnsDownChargesNothing(int status) {
        keyIsRenewed();
        expect("/v2/P/rest", withStatus(HttpStatus.valueOf(status)));

        assertTrue(startFailure().isNothingCharged());
    }

    @ParameterizedTest
    @ValueSource(ints = {408, 409, 500, 502, 503, 504})
    void aServerSideFailureLeavesTheOutcomeUnknown(int status) {
        keyIsRenewed();
        expect("/v2/P/rest", withStatus(HttpStatus.valueOf(status)));

        assertFalse(startFailure().isNothingCharged());
    }

    @Test
    void aKeyRefusedTwiceChargesNothing() {
        keyIsRenewed();
        expect("/v2/P/rest", withStatus(HttpStatus.UNAUTHORIZED));
        keyIsRenewed();
        expect("/v2/P/rest", withStatus(HttpStatus.UNAUTHORIZED));

        assertTrue(startFailure().isNothingCharged());
    }

    @Test
    void aPaymentNeverSentBecauseTheKeyCouldNotBeRenewedChargesNothing() {
        expect("/v2/S/renew-secret", withStatus(HttpStatus.SERVICE_UNAVAILABLE));

        assertTrue(startFailure().isNothingCharged());
    }

    @Test
    void anAnswerSayingFailedChargesNothing() {
        keyIsRenewed();
        expect("/v2/P/rest", withSuccess("{\"status\":\"FAILED\",\"message\":\"Insufficient funds\"}", MediaType.APPLICATION_JSON));

        assertTrue(startFailure().isNothingCharged());
    }

    @Test
    void noAnswerInTimeLeavesTheOutcomeUnknown() {
        keyIsRenewed();
        expect("/v2/P/rest", withException(new SocketTimeoutException("Read timed out")));

        assertFalse(startFailure().isNothingCharged());
    }

    @Test
    void anUnreadableAnswerLeavesTheOutcomeUnknown() {
        keyIsRenewed();
        expect("/v2/P/rest", withSuccess("<html>gateway</html>", MediaType.TEXT_HTML));

        assertFalse(startFailure().isNothingCharged());
    }
}

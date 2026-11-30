package com.ndzela.admin.recruitment;

import com.ndzela.admin.infrastructure.email.EmailDeliveryException;
import com.ndzela.admin.infrastructure.email.EmailProvider;
import com.ndzela.admin.support.AbstractIntegrationTest;
import com.ndzela.admin.user.domain.User;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.ResultActions;

import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// What staff are told about the e-mails to candidates and visitors is what really happened
class InquiryDeliveryTest extends AbstractIntegrationTest {
    private static final String INTERVIEW = OffsetDateTime.now().plusDays(3).truncatedTo(ChronoUnit.MINUTES).toString();
    private static final String ACCEPT = "{\"status\":\"ACCEPTED\",\"interviewAt\":\"" + INTERVIEW + "\",\"candidateMessage\":\"Apportez votre permis.\"}";

    @MockitoBean
    private EmailProvider email;

    private User manager;
    private User maliManager;

    @BeforeEach
    void people() {
        manager = staff("ga.manager@ndzela.test", "GA", "GESTIONNAIRE");
        maliManager = staff("ml.manager@ndzela.test", "ML", "GESTIONNAIRE");
    }

    private UUID application(String address) {
        UUID id = UUID.randomUUID();
        jdbc.update("insert into driver_applications (id, country_id, first_name, last_name, phone, email, photo_file, licence_file, id_file, status) "
                + "select ?, id, 'Jean', 'Mba', '+24162000000', ?, 'p', 'l', 'i', 'NEW' from countries where code = 'GA'", id, address);
        return id;
    }

    private UUID message() {
        UUID id = UUID.randomUUID();
        jdbc.update("insert into contact_messages (id, country_id, name, email, subject, message, status) "
                + "select ?, id, 'Awa', 'awa@example.com', 'Question', 'Bonjour', 'NEW' from countries where code = 'GA'", id);
        return id;
    }

    private ResultActions send(User as, String url, String json) throws Exception {
        return mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(json).header("Authorization", bearer(as)));
    }

    private ResultActions decide(UUID id, String json) throws Exception {
        return send(manager, "/api/v1/applications/" + id + "/status", json).andExpect(status().isOk());
    }

    private ResultActions reply(UUID id, String text) throws Exception {
        return send(manager, "/api/v1/contact-messages/" + id + "/reply", "{\"message\":\"" + text + "\"}").andExpect(status().isOk());
    }

    private void emailFails() {
        doThrow(new EmailDeliveryException("refused", null)).when(email).deliverHtmlEmail(anyString(), anyString(), anyString(), any());
    }

    private void emailWorks() {
        doNothing().when(email).deliverHtmlEmail(anyString(), anyString(), anyString(), any());
    }

    private void verifySent(int count) {
        verify(email, times(count)).deliverHtmlEmail(anyString(), anyString(), anyString(), any());
    }

    @Test
    void anAcceptedEmailIsMarkedSentWithItsTime() throws Exception {
        decide(application("jean@example.com"), ACCEPT).andExpect(jsonPath("$.emailStatus").value("SENT"))
                .andExpect(jsonPath("$.emailedAt").isNotEmpty()).andExpect(jsonPath("$.notificationFailed").value(false));

        verify(email).deliverHtmlEmail(eq("jean@example.com"), anyString(), eq("application-decision-email"), any());
    }

    @Test
    void aRefusedEmailIsNeverShownAsSentAndCanBeSentAgain() throws Exception {
        UUID id = application("jean@example.com");
        emailFails();
        decide(id, ACCEPT).andExpect(jsonPath("$.status").value("ACCEPTED")).andExpect(jsonPath("$.emailStatus").value("FAILED"))
                .andExpect(jsonPath("$.emailedAt").doesNotExist()).andExpect(jsonPath("$.notificationFailed").value(true));

        emailWorks();
        send(manager, "/api/v1/applications/" + id + "/notify", "").andExpect(status().isOk())
                .andExpect(jsonPath("$.emailStatus").value("SENT")).andExpect(jsonPath("$.notificationFailed").value(false));
    }

    @Test
    void changingOnlyTheInternalNoteSendsNothingAgainEvenAfterTheInterview() throws Exception {
        UUID id = application("jean@example.com");
        decide(id, ACCEPT);
        OffsetDateTime past = OffsetDateTime.now().minusDays(1).truncatedTo(ChronoUnit.MINUTES);
        jdbc.update("update driver_applications set interview_at = ? where id = ?", past, id);

        decide(id, "{\"status\":\"ACCEPTED\",\"note\":\"Vu\",\"interviewAt\":\"" + past + "\",\"candidateMessage\":\"Apportez votre permis.\"}")
                .andExpect(jsonPath("$.staffNote").value("Vu")).andExpect(jsonPath("$.emailStatus").value("SENT"));

        verifySent(1);
    }

    @Test
    void aChangedMessageToTheCandidateIsSentAgain() throws Exception {
        UUID id = application("jean@example.com");
        decide(id, ACCEPT);

        decide(id, "{\"status\":\"ACCEPTED\",\"interviewAt\":\"" + INTERVIEW + "\",\"candidateMessage\":\"Nouvelle adresse.\"}");

        verifySent(2);
    }

    @Test
    void aCandidateWithoutAnAddressIsShownAsNotEmailed() throws Exception {
        UUID id = application(null);

        decide(id, ACCEPT).andExpect(jsonPath("$.emailStatus").value("NO_EMAIL"));

        verify(email, never()).deliverHtmlEmail(anyString(), anyString(), anyString(), any());
        send(manager, "/api/v1/applications/" + id + "/notify", "").andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("NO_EMAIL_ON_FILE"));
    }

    @Test
    void onlyADecisionCanBeSentAndFollowUpClearsTheEmailState() throws Exception {
        UUID id = application("jean@example.com");
        send(manager, "/api/v1/applications/" + id + "/notify", "").andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("NO_DECISION_TO_SEND"));
        decide(id, ACCEPT);

        decide(id, "{\"status\":\"CONTACTED\"}").andExpect(jsonPath("$.emailStatus").value("NONE"));
    }

    @Test
    void applicationsAreCountedByStatusInTheStaffCountryOnly() throws Exception {
        application("a@example.com");
        decide(application("b@example.com"), ACCEPT);

        mvc.perform(get("/api/v1/applications/counts").header("Authorization", bearer(manager)))
                .andExpect(jsonPath("$.NEW").value(1)).andExpect(jsonPath("$.ACCEPTED").value(1)).andExpect(jsonPath("$.REJECTED").value(0));
        mvc.perform(get("/api/v1/applications/counts").header("Authorization", bearer(maliManager)))
                .andExpect(jsonPath("$.NEW").value(0)).andExpect(jsonPath("$.ACCEPTED").value(0));
    }

    @Test
    void aFailedReplyLeavesTheMessageToHandleUntilItIsReallySent() throws Exception {
        UUID id = message();
        emailFails();
        String body = reply(id, "Bonjour Awa").andExpect(jsonPath("$.status").value("NEW")).andExpect(jsonPath("$.replyFailed").value(true))
                .andExpect(jsonPath("$.replies[0].status").value("FAILED")).andReturn().getResponse().getContentAsString();
        String replyId = com.jayway.jsonpath.JsonPath.read(body, "$.replies[0].id");
        String again = "/api/v1/contact-messages/" + id + "/replies/" + replyId + "/resend";

        send(maliManager, again, "").andExpect(status().isNotFound());
        emailWorks();
        send(manager, again, "").andExpect(status().isOk()).andExpect(jsonPath("$.status").value("HANDLED"))
                .andExpect(jsonPath("$.replyFailed").value(false)).andExpect(jsonPath("$.replies.length()").value(1))
                .andExpect(jsonPath("$.replies[0].status").value("SENT"));
        send(manager, again, "").andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.code").value("REPLY_ALREADY_SENT"));
    }

    @Test
    void everyReplyIsKeptInOrderWithWhoSentIt() throws Exception {
        UUID id = message();
        reply(id, "Premier");
        reply(id, "Second");

        mvc.perform(get("/api/v1/contact-messages").header("Authorization", bearer(manager)))
                .andExpect(jsonPath("$.items[0].replies[0].message").value("Premier"))
                .andExpect(jsonPath("$.items[0].replies[1].message").value("Second"))
                .andExpect(jsonPath("$.items[0].replies[1].sentBy").value("ga.manager@ndzela.test"));
        mvc.perform(get("/api/v1/contact-messages").header("Authorization", bearer(maliManager))).andExpect(jsonPath("$.total").value(0));
    }
}

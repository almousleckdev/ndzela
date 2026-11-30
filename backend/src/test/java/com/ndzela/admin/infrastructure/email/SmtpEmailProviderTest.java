package com.ndzela.admin.infrastructure.email;

import org.junit.jupiter.api.Test;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.test.util.ReflectionTestUtils;
import org.thymeleaf.spring6.SpringTemplateEngine;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

// A mail server that cannot take the e-mail: nothing listens on the port
class SmtpEmailProviderTest {
    private SmtpEmailProvider provider() {
        JavaMailSenderImpl sender = new JavaMailSenderImpl();
        sender.setHost("localhost");
        sender.setPort(1);
        SmtpEmailProvider provider = new SmtpEmailProvider(sender, new SpringTemplateEngine());
        ReflectionTestUtils.setField(provider, "fromEmail", "noreply@ndzela.test");
        return provider;
    }

    @Test
    void aConfirmedSendReportsThatTheServerDidNotTakeTheEmail() {
        assertThrows(EmailDeliveryException.class, () -> provider().deliverHtmlEmail("a@example.com", "Sujet", "any", Map.of()));
    }

    @Test
    void aBackgroundSendOnlyLogsTheFailure() {
        assertDoesNotThrow(() -> provider().sendHtmlEmail("a@example.com", "Sujet", "any", Map.of()));
    }
}

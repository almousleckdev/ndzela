package com.ndzela.admin.infrastructure.email;

import java.util.Map;

public interface EmailProvider {
    /** Sends in the background; a failure is only logged. */
    void sendHtmlEmail(String to, String subject, String templateName, Map<String, Object> variables);

    /** Sends now and returns once the mail service accepted the e-mail; it may still bounce later. */
    void deliverHtmlEmail(String to, String subject, String templateName, Map<String, Object> variables);
}

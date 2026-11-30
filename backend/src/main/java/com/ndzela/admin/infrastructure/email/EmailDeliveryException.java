package com.ndzela.admin.infrastructure.email;

// The mail service did not accept the e-mail
public class EmailDeliveryException extends RuntimeException {
    public EmailDeliveryException(String message, Throwable cause) {
        super(message, cause);
    }
}

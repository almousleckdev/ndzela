package com.ndzela.admin.recruitment.api.dto;

import com.ndzela.admin.recruitment.domain.ContactReply;
import com.ndzela.admin.recruitment.domain.EmailStatus;

import java.time.OffsetDateTime;
import java.util.UUID;

public record ReplyResponse(UUID id, String message, String sentBy, OffsetDateTime sentAt, EmailStatus status) {
    public static ReplyResponse from(ContactReply reply) {
        return new ReplyResponse(reply.getId(), reply.getBody(), reply.getSentBy(), reply.getSentAt(), reply.getDeliveryStatus());
    }
}

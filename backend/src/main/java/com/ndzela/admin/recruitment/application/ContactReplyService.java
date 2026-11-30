package com.ndzela.admin.recruitment.application;

import com.ndzela.admin.audit.application.AuditService;
import com.ndzela.admin.common.exception.BusinessRuleViolationException;
import com.ndzela.admin.common.exception.ResourceNotFoundException;
import com.ndzela.admin.common.security.Actor;
import com.ndzela.admin.recruitment.api.dto.MessageResponse;
import com.ndzela.admin.recruitment.domain.ContactMessage;
import com.ndzela.admin.recruitment.domain.ContactMessageRepository;
import com.ndzela.admin.recruitment.domain.ContactReply;
import com.ndzela.admin.recruitment.domain.ContactReplyRepository;
import com.ndzela.admin.recruitment.domain.EmailStatus;
import com.ndzela.admin.recruitment.domain.MessageStatus;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

// E-mails a visitor the reply and keeps each one. A message is handled only by a reply that really went out.
@Service
@RequiredArgsConstructor
public class ContactReplyService {
    private final ContactMessageRepository messages;
    private final ContactReplyRepository replies;
    private final ContactMessageNotifier notifier;
    private final AuditService audit;

    @Transactional
    public MessageResponse reply(UUID messageId, String text) {
        ContactMessage message = message(messageId);
        requireAddress(message);
        ContactReply reply = ContactReply.builder().messageId(messageId).body(text).build();
        deliver(message, reply);
        replies.save(reply);
        audit.record("MESSAGE_REPLIED", "CONTACT_MESSAGE", messageId.toString(), message.getName(), message.getCountryId(), failure(reply));
        return response(message);
    }

    @Transactional
    public MessageResponse sendAgain(UUID messageId, UUID replyId) {
        ContactMessage message = message(messageId);
        requireAddress(message);
        ContactReply reply = replies.findByIdAndMessageId(replyId, messageId).orElseThrow(() -> new ResourceNotFoundException("Reply not found."));
        if (reply.getDeliveryStatus() == EmailStatus.SENT) {
            throw new BusinessRuleViolationException("REPLY_ALREADY_SENT", "This reply was already sent.");
        }
        deliver(message, reply);
        audit.record("MESSAGE_REPLY_RESENT", "CONTACT_MESSAGE", messageId.toString(), message.getName(), message.getCountryId(), failure(reply));
        return response(message);
    }

    private void deliver(ContactMessage message, ContactReply reply) {
        boolean sent = notifier.send(message, reply.getBody());
        OffsetDateTime now = OffsetDateTime.now();
        reply.setDeliveryStatus(sent ? EmailStatus.SENT : EmailStatus.FAILED);
        reply.setSentBy(Actor.name());
        reply.setSentAt(now);
        message.setReplyMessage(reply.getBody());
        message.setRepliedBy(Actor.name());
        message.setRepliedAt(now);
        message.setReplyFailed(!sent);
        if (sent) {
            message.setStatus(MessageStatus.HANDLED);
            message.setHandledBy(Actor.name());
            message.setHandledAt(now);
        }
    }

    private MessageResponse response(ContactMessage message) {
        return MessageResponse.from(message, replies.findByMessageIdInOrderBySentAt(List.of(message.getId())));
    }

    private static void requireAddress(ContactMessage message) {
        if (message.getEmail() == null) {
            throw new BusinessRuleViolationException("NO_EMAIL_ON_FILE", "This visitor left no e-mail address.");
        }
    }

    private static String failure(ContactReply reply) {
        return reply.getDeliveryStatus() == EmailStatus.FAILED ? "e-mail failed to send" : null;
    }

    private ContactMessage message(UUID id) {
        return messages.findById(id).orElseThrow(() -> new ResourceNotFoundException("Message not found."));
    }
}

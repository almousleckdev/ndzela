package com.ndzela.admin.recruitment.application;

import com.ndzela.admin.infrastructure.storage.FileContent;
import com.ndzela.admin.common.security.Actor;
import com.ndzela.admin.audit.application.AuditService;
import com.ndzela.admin.common.exception.BusinessRuleViolationException;
import com.ndzela.admin.common.exception.ResourceNotFoundException;
import com.ndzela.admin.common.web.dto.PageResponse;
import com.ndzela.admin.infrastructure.storage.DocumentStorage;
import com.ndzela.admin.recruitment.api.dto.ApplicationResponse;
import com.ndzela.admin.recruitment.api.dto.MessageResponse;
import com.ndzela.admin.recruitment.domain.ApplicationStatus;
import com.ndzela.admin.recruitment.domain.ContactMessage;
import com.ndzela.admin.recruitment.domain.ContactMessageRepository;
import com.ndzela.admin.recruitment.domain.ContactReply;
import com.ndzela.admin.recruitment.domain.ContactReplyRepository;
import com.ndzela.admin.recruitment.domain.DriverApplication;
import com.ndzela.admin.recruitment.domain.DriverApplicationRepository;
import com.ndzela.admin.recruitment.domain.MessageStatus;

import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

// What staff do with the applications and messages the website received.
@Service
@RequiredArgsConstructor
public class InquiryService {
    private final DriverApplicationRepository applications;
    private final ContactMessageRepository messages;
    private final DocumentStorage storage;
    private final AuditService audit;
    private final ContactReplyRepository replies;

    private static final OffsetDateTime DISTANT_PAST = OffsetDateTime.now().minusYears(100);
    private static final OffsetDateTime DISTANT_FUTURE = OffsetDateTime.now().plusYears(100);

    @Transactional(readOnly = true)
    public PageResponse<ApplicationResponse> listApplications(ApplicationStatus status, String q, OffsetDateTime from, OffsetDateTime to, int page, int size) {
        List<ApplicationStatus> statuses = status == null ? Arrays.asList(ApplicationStatus.values()) : List.of(status);
        return PageResponse.from(applications.search(statuses, pattern(q), from != null ? from : DISTANT_PAST, to != null ? to : DISTANT_FUTURE, PageRequest.of(page, size)), ApplicationResponse::from);
    }

    @Transactional(readOnly = true)
    public ApplicationResponse getApplication(UUID id) {
        return ApplicationResponse.from(application(id));
    }

    @Transactional(readOnly = true)
    public Map<ApplicationStatus, Long> applicationCounts() {
        Map<ApplicationStatus, Long> counts = new EnumMap<>(ApplicationStatus.class);
        Arrays.stream(ApplicationStatus.values()).forEach(status -> counts.put(status, applications.countByStatus(status)));
        return counts;
    }

    @Transactional(readOnly = true)
    public FileContent applicationFile(UUID id, String kind) {
        DriverApplication application = application(id);
        String name = switch (kind.toLowerCase(Locale.ROOT)) {
            case "photo" -> application.getPhotoFile();
            case "licence" -> application.getLicenceFile();
            case "id" -> application.getIdFile();
            case "address-proof" -> application.getAddressProofFile();
            case "seeg-receipt" -> application.getSeegReceiptFile();
            case "cv" -> application.getCvFile();
            default -> throw new BusinessRuleViolationException("INVALID_FILE_KIND", "Unknown file kind.");
        };
        Resource resource = name == null ? null : storage.load(name);
        if (resource == null) {
            throw new ResourceNotFoundException("File not found.");
        }
        return new FileContent(resource, DocumentStorage.contentType(name));
    }

    @Transactional(readOnly = true)
    public PageResponse<MessageResponse> listMessages(MessageStatus status, String q, int page, int size) {
        List<MessageStatus> statuses = status == null ? Arrays.asList(MessageStatus.values()) : List.of(status);
        PageResponse<ContactMessage> found = PageResponse.from(messages.search(statuses, pattern(q), PageRequest.of(page, size)), Function.identity());
        Map<UUID, List<ContactReply>> sent = replies.findByMessageIdInOrderBySentAt(found.items().stream().map(ContactMessage::getId).toList()).stream()
                .collect(Collectors.groupingBy(ContactReply::getMessageId));
        return new PageResponse<>(found.items().stream().map(m -> MessageResponse.from(m, sent.getOrDefault(m.getId(), List.of()))).toList(), found.page(), found.size(), found.total());
    }

    @Transactional
    public MessageResponse handleMessage(UUID id) {
        ContactMessage message = message(id);
        message.setStatus(MessageStatus.HANDLED);
        message.setHandledBy(Actor.name());
        message.setHandledAt(OffsetDateTime.now());
        return MessageResponse.from(message, replies.findByMessageIdInOrderBySentAt(List.of(id)));
    }

    @Transactional
    public void deleteApplication(UUID id) {
        DriverApplication application = application(id);
        java.util.stream.Stream.of(application.getPhotoFile(), application.getLicenceFile(), application.getIdFile(), application.getAddressProofFile(), application.getSeegReceiptFile())
                .forEach(storage::delete);
        applications.delete(application);
        audit.record("APPLICATION_DELETED", "DRIVER_APPLICATION", id.toString(), application.getFirstName() + " " + application.getLastName(), application.getCountryId(), null);
    }

    @Transactional
    public void deleteMessage(UUID id) {
        ContactMessage message = message(id);
        messages.delete(message);
        audit.record("MESSAGE_DELETED", "CONTACT_MESSAGE", id.toString(), message.getName(), message.getCountryId(), null);
    }

    private ContactMessage message(UUID id) {
        return messages.findById(id).orElseThrow(() -> new ResourceNotFoundException("Message not found."));
    }

    @Transactional(readOnly = true)
    public long newCount() {
        return applications.countByStatus(ApplicationStatus.NEW) + messages.countByStatus(MessageStatus.NEW);
    }

    private DriverApplication application(UUID id) {
        return applications.findById(id).orElseThrow(() -> new ResourceNotFoundException("Application not found."));
    }

    private static String pattern(String q) {
        return q == null || q.isBlank() ? "%" : "%" + q.trim().toLowerCase(Locale.ROOT).replace("%", "").replace("_", "") + "%";
    }
}

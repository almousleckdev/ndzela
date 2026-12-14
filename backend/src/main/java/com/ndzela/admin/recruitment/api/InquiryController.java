package com.ndzela.admin.recruitment.api;

import com.ndzela.admin.common.web.dto.PageResponse;
import com.ndzela.admin.recruitment.api.dto.ApplicationResponse;
import com.ndzela.admin.recruitment.api.dto.ApplicationStatusRequest;
import com.ndzela.admin.recruitment.api.dto.MessageReplyRequest;
import com.ndzela.admin.recruitment.api.dto.MessageResponse;
import com.ndzela.admin.recruitment.application.ApplicationDecisionService;
import com.ndzela.admin.recruitment.application.ContactReplyService;
import com.ndzela.admin.recruitment.application.InquiryService;
import com.ndzela.admin.recruitment.domain.ApplicationStatus;
import com.ndzela.admin.recruitment.domain.MessageStatus;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.OffsetDateTime;
import java.util.Map;
import java.util.UUID;

// Staff side of the public website
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class InquiryController {
    private final InquiryService inquiries;
    private final ApplicationDecisionService decisions;
    private final ContactReplyService replies;

    @GetMapping("/applications")
    @PreAuthorize("hasAuthority('inquiries:read')")
    public PageResponse<ApplicationResponse> applications(@RequestParam(required = false) ApplicationStatus status, @RequestParam(required = false) String q,
                                                          @RequestParam(required = false) OffsetDateTime from, @RequestParam(required = false) OffsetDateTime to,
                                                          @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return inquiries.listApplications(status, q, from, to, page, size);
    }

    @GetMapping("/applications/counts")
    @PreAuthorize("hasAuthority('inquiries:read')")
    public Map<ApplicationStatus, Long> applicationCounts() {
        return inquiries.applicationCounts();
    }

    @GetMapping("/applications/{id}")
    @PreAuthorize("hasAuthority('inquiries:read')")
    public ApplicationResponse application(@PathVariable UUID id) {
        return inquiries.getApplication(id);
    }

    @GetMapping("/applications/{id}/files/{kind}")
    @PreAuthorize("hasAuthority('inquiries:read')")
    public ResponseEntity<Resource> file(@PathVariable UUID id, @PathVariable String kind) {
        var content = inquiries.applicationFile(id, kind);
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(content.contentType())).cacheControl(CacheControl.noStore()).body(content.resource());
    }

    @PostMapping("/applications/{id}/status")
    @PreAuthorize("hasAuthority('inquiries:manage')")
    public ApplicationResponse updateApplication(@PathVariable UUID id, @Valid @RequestBody ApplicationStatusRequest request) {
        return decisions.decide(id, request);
    }

    @PostMapping("/applications/{id}/notify")
    @PreAuthorize("hasAuthority('inquiries:manage')")
    public ApplicationResponse notifyCandidate(@PathVariable UUID id) {
        return decisions.sendAgain(id);
    }

    @DeleteMapping("/applications/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('inquiries:manage')")
    public void deleteApplication(@PathVariable UUID id) {
        inquiries.deleteApplication(id);
    }

    @GetMapping("/contact-messages")
    @PreAuthorize("hasAuthority('inquiries:read')")
    public PageResponse<MessageResponse> messages(@RequestParam(required = false) MessageStatus status, @RequestParam(required = false) String q,
                                                  @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return inquiries.listMessages(status, q, page, size);
    }

    @PostMapping("/contact-messages/{id}/handle")
    @PreAuthorize("hasAuthority('inquiries:manage')")
    public MessageResponse handle(@PathVariable UUID id) {
        return inquiries.handleMessage(id);
    }

    @PostMapping("/contact-messages/{id}/reply")
    @PreAuthorize("hasAuthority('inquiries:manage')")
    public MessageResponse reply(@PathVariable UUID id, @Valid @RequestBody MessageReplyRequest request) {
        return replies.reply(id, request.message());
    }

    @PostMapping("/contact-messages/{id}/replies/{replyId}/resend")
    @PreAuthorize("hasAuthority('inquiries:manage')")
    public MessageResponse resend(@PathVariable UUID id, @PathVariable UUID replyId) {
        return replies.sendAgain(id, replyId);
    }

    @DeleteMapping("/contact-messages/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('inquiries:manage')")
    public void deleteMessage(@PathVariable UUID id) {
        inquiries.deleteMessage(id);
    }

    @GetMapping("/inquiries/new-count")
    @PreAuthorize("hasAuthority('inquiries:read')")
    public Map<String, Long> newCount() {
        return Map.of("count", inquiries.newCount());
    }
}

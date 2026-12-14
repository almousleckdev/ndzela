package com.ndzela.admin.recruitment.application;

import com.ndzela.admin.audit.application.AuditService;
import com.ndzela.admin.common.exception.BusinessRuleViolationException;
import com.ndzela.admin.common.exception.ResourceNotFoundException;
import com.ndzela.admin.common.security.Actor;
import com.ndzela.admin.common.text.Strings;
import com.ndzela.admin.recruitment.api.dto.ApplicationResponse;
import com.ndzela.admin.recruitment.api.dto.ApplicationStatusRequest;
import com.ndzela.admin.recruitment.domain.ApplicationStatus;
import com.ndzela.admin.recruitment.domain.DriverApplication;
import com.ndzela.admin.recruitment.domain.DriverApplicationRepository;
import com.ndzela.admin.recruitment.domain.EmailStatus;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import java.util.UUID;

// The answer to a candidate: e-mailed when it changes, or when staff ask to send it again.
@Service
@RequiredArgsConstructor
public class ApplicationDecisionService {
    private final DriverApplicationRepository applications;
    private final ApplicationNotifier notifier;
    private final AuditService audit;

    @Transactional
    public ApplicationResponse decide(UUID id, ApplicationStatusRequest request) {
        ApplicationStatus status = request.status();
        DriverApplication application = application(id);
        String message = decides(status) ? Strings.blankToNull(request.candidateMessage()) : null;
        // CONTACTED schedules the interview; ACCEPTED/REJECTED are the final decision and keep whatever interview date was already set.
        OffsetDateTime interviewAt = status == ApplicationStatus.CONTACTED ? request.interviewAt()
                : status == ApplicationStatus.NEW ? null : application.getInterviewAt();
        boolean changed = status != application.getStatus() || !Objects.equals(message, application.getCandidateMessage()) || !sameMinute(interviewAt, application.getInterviewAt());
        if (status == ApplicationStatus.CONTACTED && (interviewAt == null || (changed && interviewAt.isBefore(OffsetDateTime.now())))) {
            throw new BusinessRuleViolationException("INTERVIEW_DATE_REQUIRED", "Choose a future date and time for the interview.");
        }
        if (status == ApplicationStatus.REJECTED && message == null) {
            throw new BusinessRuleViolationException("REASON_REQUIRED", "Give the candidate the reason.");
        }
        application.setStatus(status);
        application.setStaffNote(Strings.blankToNull(request.note()));
        application.setInterviewAt(interviewAt);
        application.setCandidateMessage(message);
        application.setReviewedBy(Actor.name());
        application.setReviewedAt(OffsetDateTime.now());
        if (!decides(status)) {
            record(application, EmailStatus.NONE);
        } else if (changed) {
            email(application);
        }
        audit.record("APPLICATION_" + status, "DRIVER_APPLICATION", id.toString(), name(application), application.getCountryId(), failure(application));
        return ApplicationResponse.from(application);
    }

    @Transactional
    public ApplicationResponse sendAgain(UUID id) {
        DriverApplication application = application(id);
        if (!decides(application.getStatus())) {
            throw new BusinessRuleViolationException("NO_DECISION_TO_SEND", "Accept or refuse the application first.");
        }
        if (application.getEmail() == null) {
            throw new BusinessRuleViolationException("NO_EMAIL_ON_FILE", "This candidate left no e-mail address.");
        }
        email(application);
        audit.record("APPLICATION_EMAIL_RESENT", "DRIVER_APPLICATION", id.toString(), name(application), application.getCountryId(), failure(application));
        return ApplicationResponse.from(application);
    }

    private void email(DriverApplication application) {
        if (application.getEmail() == null) {
            record(application, EmailStatus.NO_EMAIL);
        } else {
            record(application, notifier.send(application) ? EmailStatus.SENT : EmailStatus.FAILED);
        }
    }

    private static void record(DriverApplication application, EmailStatus status) {
        application.setEmailStatus(status);
        application.setEmailedAt(status == EmailStatus.SENT ? OffsetDateTime.now() : null);
        application.setNotificationFailed(status == EmailStatus.FAILED);
    }

    private static boolean decides(ApplicationStatus status) {
        return status == ApplicationStatus.CONTACTED || status == ApplicationStatus.ACCEPTED || status == ApplicationStatus.REJECTED;
    }

    // The form edits the interview to the minute
    private static boolean sameMinute(OffsetDateTime one, OffsetDateTime other) {
        return one == null || other == null ? one == other : one.truncatedTo(ChronoUnit.MINUTES).isEqual(other.truncatedTo(ChronoUnit.MINUTES));
    }

    private static String failure(DriverApplication application) {
        return application.getEmailStatus() == EmailStatus.FAILED ? "e-mail failed to send" : null;
    }

    private static String name(DriverApplication application) {
        return application.getFirstName() + " " + application.getLastName();
    }

    private DriverApplication application(UUID id) {
        return applications.findById(id).orElseThrow(() -> new ResourceNotFoundException("Application not found."));
    }
}

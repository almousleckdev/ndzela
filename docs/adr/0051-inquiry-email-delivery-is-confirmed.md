# ADR-0051: The inquiry e-mails are confirmed before staff are told they were sent

- **Status:** Accepted (approved by the user, 2026-11-30)

## Context
Every e-mail was sent in the background and its failure only logged. The recruitment screens therefore reported
success even when the mail server refused the e-mail, and `notification_failed` / `reply_failed` could never turn on.
Saving an accepted or refused application also e-mailed the candidate again, even for an internal note.

## Approaches
1. **Send while the request waits (chosen).** Uses the current mail setup; saving takes a few seconds longer.
2. Outbox with automatic retries: survives short outages, more moving parts.
3. A mail service with delivery reports: also reports bounces; needs a verified domain and webhooks.

## Decision
- `EmailProvider.deliverHtmlEmail` sends immediately and throws `EmailDeliveryException`. It is used for candidate
  decisions and contact replies. Other e-mails keep using the background `sendHtmlEmail`.
- Applications carry `email_status` (`NONE`, `SENT`, `FAILED`, `NO_EMAIL`, `UNVERIFIED`) and `emailed_at`.
  `SENT` means the mail service accepted the e-mail, **not** that it reached the inbox.
- A decision is e-mailed only when the status, the interview time or the message to the candidate changes, or when staff
  use `POST /applications/{id}/notify`. A past interview does not block editing the internal note.
- Every contact reply is kept in `contact_replies`. A failed reply leaves the message to handle;
  `POST /contact-messages/{id}/replies/{replyId}/resend` sends it again.
- E-mails sent before this change are `UNVERIFIED`.
- `GET /applications/counts` gives the number of applications per status.

## Consequences
The request holds its transaction while the mail server answers, bounded by the SMTP time limits. A bounce or a spam
filter is still invisible; knowing that needs approach 3. `MAIL_PROVIDER=log` (development) reports `SENT`.

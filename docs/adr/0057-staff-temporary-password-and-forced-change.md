# ADR-0057: The super admin sets a temporary password for a staff account, with a forced change at next sign-in

- **Status:** Accepted
- **Date:** 2026-12-11

## Context
Staff accounts had no admin-driven way to recover a lost password — only MFA reset (`POST /users/{id}/reset-mfa`) existed, which helps a staff member who lost their authenticator, not one who forgot their password. Drivers already have this exact recovery path (ADR-0036); staff did not.

## Decision
- A new permission `users:credentials` (SUPER_ADMIN only by default; migration V85) gates `POST /users/{id}/password-reset`, mirroring `drivers:credentials`'s shape exactly: the admin sets (or generates in the browser) a temporary password, the backend never returns, logs or audits it, the staff member's existing sessions close immediately (refresh tokens and `session_id` revoked), and the account is flagged `must_change_password`.
- The flag is enforced at the very next sign-in: `AuthService.startLogin` returns `LoginStep.PASSWORD_CHANGE_REQUIRED` instead of sending an OTP when the flag is set, re-using the same `PASSWORD_VERIFIED`-stage challenge token the normal flow already issues. A new endpoint, `POST /auth/password-change`, consumes that token, requires `@StrongPassword` (unlike the admin-set temporary password, which stays weaker — 8 to 72 characters, no special-character requirement — because it is meant to be read aloud over the phone, exactly like the driver feature's temporary password), clears the flag, and then continues the flow exactly like a normal login: it sends the email OTP and returns `LoginStep.EMAIL_OTP`. 2FA is never skipped or weakened by this step.
- `users.last_login_at` (set in `AuthService.completeLogin`) and online status (read from the existing Redis refresh-token session index, `RefreshTokenService.hasActiveSession`) are unrelated features added in the same migration and the same `/users` list response, because they were requested together: `/users` now shows whether each staff account is currently signed in and when it last signed in.

## Consequences
- Positive: a staff member who forgot their password can be recovered without emailing a reset link to an account that may itself be the thing they can't access; no secret travels back through the API; the action is audited (`STAFF_PASSWORD_RESET`); the forced-change step cannot be used to finish signing in without the normal email code (and authenticator code, once enabled).
- Negative: the super admin sees the temporary password and is trusted to relay it; it is valid, unchanged, until the staff member changes it at their next sign-in attempt.

## Alternatives considered
- Reuse the existing "forgot password" (emailed code) flow: fails for the same reason it fails for drivers — it assumes the account's email is reachable and intact, which is not guaranteed for every kind of lockout this is meant to cover.
- Apply `@StrongPassword` to the admin-set temporary password: would conflict with the generator's deliberate exclusion of special and visually-confusable characters, chosen so the password can be read aloud; the real password strength requirement is enforced one step later, on the password the staff member chooses for themselves.
- Make online status a real-time heartbeat: more infrastructure for a feature that only needs "signed in within the last day or so"; the existing Redis session index already answers that.

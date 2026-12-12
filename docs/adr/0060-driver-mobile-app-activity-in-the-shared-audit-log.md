# ADR-0060: Driver mobile-app activity joins the shared audit log, tagged by actor type

- **Status:** Accepted
- **Date:** 2026-12-12

## Context
The Journal d'audit (`audit_logs`) has only ever recorded staff actions: logins, logouts, page views,
and every create/update/delete a staff member performs from the web admin. Nothing a driver does in
the Flutter mobile app — signing in, failing to sign in, being locked out after repeated failures, or
attempting a rent payment — was recorded anywhere. Support staff investigating "why can't this driver
log in" or "did this payment actually reach us" had no record to look at beyond the driver's current
`failedLoginAttempts`/`loginLockedUntil` columns, which hold only the latest state, not a history.

Staff want both kinds of activity visible from the same screen, but kept visually and operationally
separate — a Chauffeurs tab should not be buried in hundreds of staff `PAGE_VIEWED` rows, and a staff
member's own activity list should not be cluttered with driver payment attempts.

## Decision
- **One table, tagged.** Driver activity is recorded into the existing `audit_logs` table rather than a
  new `driver_activity_logs` table: it is the same shape of fact (who did what, when, with what
  result), already append-only, already tenant-scoped, already exported. A new `actor_type` column
  (`STAFF` default, `DRIVER` for driver-originated rows) lets the UI and the query layer split the two
  without duplicating the storage, export, or retention mechanics.
- **New `AuditService` methods, driver-specific:** `recordDriverSignIn`, `recordDriverLogout`,
  `recordDriverLockout`, `recordDriverPayment`. Each tags `actorType=DRIVER`, uses the driver's own
  name as the actor (not a staff email), and targets `DRIVER`/the driver's id — so a driver's own
  entries are both human-readable and filterable by `targetId`. `recordDriverLockout` replaces the
  pre-existing ad-hoc call in `DriverLoginAttempts` that mistagged a driver lockout as a staff action
  and used the raw driver UUID as its display label.
- **Wired at every driver-auth and payment-attempt outcome:** `DriverAuthService` records a sign-in
  success, a wrong-password failure, a blocked-account rejection, an inactive-country rejection, an
  unknown-identifier attempt (mirroring how staff's own unknown-email login attempts are already
  audited), and a logout; `PaymentIntentStore` records a payment success, failure, or expiry.
  `recordDriverSignIn`/`recordDriverLogout`/`recordDriverLockout` run in their own transaction
  (`REQUIRES_NEW`), the same reasoning as staff's `recordSignIn`: a failed request must still leave its
  record. `recordDriverPayment` joins the caller's transaction instead, so it rolls back together with
  the payment it describes, matching the existing `PAYMENT_UNDERPAID` precedent.
- **Driver search goes through the driver module's own public service, never its repository.** The
  Chauffeurs tab's free-text name/phone/email search calls a new `DriverQueryService.matchingIds(q)`
  (reusing the drivers list's own filter `Specification`), then the audit query filters
  `targetId IN (...)` — keeping the module-boundary rule intact instead of re-implementing driver
  search inside the audit module.
- **New query filters, additive:** `actorType` (exact match, STAFF/DRIVER) and `targetId` (exact
  match) on `GET /audit` and `GET /audit/export`, plus `driverQuery` (free text, search endpoint only).
  All three are optional and leave every existing call untouched.
- **Frontend:** the Journal d'audit page gets an Équipe/Chauffeurs tab switcher reusing the existing
  day-grouped activity list and detail dialog; each driver's own profile page gets a "Journal d'audit"
  card scoped to that one driver (`targetId=<driverId>`), showing logins, lockouts, and payment
  attempts from their mobile app.

## Consequences
- Driver activity is now permanently recorded and visible without a second storage mechanism, second
  export path, or second retention policy to maintain.
- `ADMIN` and `SUPER_ADMIN` (the roles with `audit:read`) see driver activity the same way they see
  staff activity, scoped to their own country exactly as before — no change to who can see what, only
  to what is now recorded.
- A few hundred existing `audit_logs` rows predate this change and default to `actor_type = 'STAFF'`,
  which is correct: every row before this ADR was staff-originated.

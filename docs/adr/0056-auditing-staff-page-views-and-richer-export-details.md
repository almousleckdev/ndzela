# ADR-0056: Auditing staff page views and richer export details

- **Status:** Accepted
- **Date:** 2026-12-11

## Context
Staff asked for two improvements to the "Journal d'audit" (audit log): visibility into which pages staff actually open (not just the writes they make), and more informative detail text on export rows, which previously only said "<N> lignes" regardless of format or active filters. Separately, the audit trail recorded a sign-in email as the actor but never the staff member's real name, making the log harder to read for anyone unfamiliar with staff logins.

## Decision
- **Which page was visited is reported by the frontend, not inferred.** Two approaches were considered: (A) infer page visits from the GET-endpoint traffic the backend already receives, or (B) have the dashboard explicitly fire a "page opened" beacon on every route change. B was chosen: table filters, pagination and search all live in plain React state (`use-table-query.ts`), never in the URL, so a route-change signal (`usePathname()`) is clean and non-noisy by construction, with no risk of over-counting from incidental API calls.
- **`AuditedPage`** (`audit.domain`) is a closed enum of the ~17 destinations reachable from the dashboard's navigation (sidebar items plus header-only routes like profile, settings, notifications, and the driver-contracts view), each with a French label used as both the audit `target` and the frontend's display string.
- **Dedup is a skip-the-insert rule, not an update.** `audit_logs` is append-only (a DB trigger blocks UPDATE/DELETE), so repeated `PAGE_VIEWED` rows for the same actor and page within a 2-minute window are never written in the first place: `AuditService.recordPageView` looks up the most recent matching row (`AuditLogRepository.findFirstByActorAndActionAndTargetOrderByCreatedAtDesc`) and skips the insert if it falls inside the window. Two different actors on the same page always get their own rows — the dedup key is per-actor.
- **`POST /api/v1/audit/page-views`** needs only authentication, no new permission: recording that a page was opened is not a privileged write, any more than loading the page itself is.
- **Staff names are captured at write time, not resolved at read time.** `AuditLog` gained a nullable `actor_name` column (migration V83), populated only when the signed-in principal is a `SecurityUser` with both a first and last name — i.e. staff only. Drivers and system actions are unaffected: their display logic (`AuditActors.display`) is unchanged and falls back to it exactly as before when `actor_name` is absent.
- **Export detail text is built by one helper, not duplicated nine times.** `ExportAuditDetail.describe(format, rowCount, filters...)` and `ExportAuditDetail.dateRange(from, to)` (`common.export`) produce strings like `"Excel · 128 lignes · statut : Actif · du 01/01/2026 au 31/01/2026"`. Every export call site (drivers, vehicles, payments, accounts, earnings, users, audit log, charging sessions, recharges) was updated to pass its actual format and active filters through this helper instead of a bare row count.

## Consequences
- The audit log now carries a new, high-volume action (`PAGE_VIEWED`) alongside the existing write actions; the 2-minute dedup keeps normal browsing from flooding the log, but a staff member alternating rapidly between two pages still produces one row per switch, which is the intended signal.
- `actor_name` is nullable and only ever staff-populated; a report or query that needs "who did this" for every actor type still needs the existing `AuditActors.display` logic, not a raw column read.
- Export "details" strings changed shape (format prefix, filter suffixes) for every export action; the one pre-existing test that pinned the old literal string (`ExportsTest`) was updated accordingly. No other test asserted on the old format.

## UI follow-up (2026-12-11)
The `PAGE_VIEWED` volume this ADR introduced made `/audit` noisy to read: a staff member browsing for a few minutes could push several same-actor rows to the top of the list. A later change added a click-through detail view (showing, among other already-recorded fields, the IP address and request id this ADR's `AuditLog` always stored but the UI never displayed), grouped rows by day ("Aujourd'hui" / "Hier" / a full date), and collapsed a run of consecutive same-actor, same-country page views into one expandable summary line. None of this touches what this ADR decided: recording and the 2-minute dedup window are unchanged, and every write action stays its own, always-visible row.

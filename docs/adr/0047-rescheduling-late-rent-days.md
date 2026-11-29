# ADR-0047: Late rent days can be pushed to the end of the contract (rééchelonner)

- **Status:** Accepted
- **Date:** 2026-11-19

## Context
A driver may have 4 late days that staff agree he will pay later. Cancelling them (ADR-0043) would lose the rent; the days should be pushed to the end of the contract.

## Decision
- A super admin or admin with `payments:reschedule_days` (SUPER_ADMIN, ADMIN by default, V70) picks late unpaid days of the driver's active contract (same rule as cancelling: `DAY_NOT_PAYABLE` otherwise) and a mandatory reason: `POST /payments/accounts/{driverId}/rescheduled-days {days, reason}`, listed by `GET`, undone by `DELETE .../{id}`. Each day is stored in `rescheduled_rent_days` with the next working day (Sundays skipped) after the contract end, or after the last pushed day.
- The original day is no longer charged (so arrears levels, the automatic suspension and the app recompute), and the rent is charged on its new day once that day comes, so the contract is extended by as many working days. The contract's printed end date and 1 248 days do not change. Undoing a push charges the original day again.
- Audited: `RENT_DAYS_RESCHEDULED`, `RENT_RESCHEDULE_UNDONE`. Dashboard: "Rééchelonner des jours" in the driver actions.

## Consequences
Pushing a day that is itself a pushed day moves it again to a later day. Leaves and pauses on the new day do not move it.

## Amendment (2026-11-29): pushed days are shown on the driver page
Because the contract's day count and printed end date do not move, staff could not tell that days had been pushed. The driver page now lists them under "Jours rééchelonnés" (original day, new day with its year, reason, who and when, last pushed day), and the payments section reloads after a driver action. Anyone with `payments:read` may read the list (`GET .../rescheduled-days`); pushing and undoing still need `payments:reschedule_days`. The drivers list labels each driver with pushed days on the active contract "Rééchelonné · N jours", from one call per page: `GET /api/v1/payments/rescheduled-days/counts?driverIds=...` (at most 200 ids, same read access). The drivers page has a "Rééchelonnés" tab with its count (`scope=RESCHEDULED`, also needs `payments:read`; `rescheduled` in the driver stats). The export button is hidden on that tab because the export does not filter by tab.

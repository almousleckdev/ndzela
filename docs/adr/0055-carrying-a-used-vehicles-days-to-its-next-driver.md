# ADR-0055: Carrying a used vehicle's days to its next driver

- **Status:** Superseded by [ADR-0058](0058-mandatory-automatic-day-carry-over.md)
- **Date:** 2026-12-10

## Context
A Gabon car contract runs a fixed 1,248 billable days. When a car that already served one driver for, say, 200 days becomes free and is assigned to a *different, new* driver, the system always opened a fresh 1,248-day contract for the car's full remaining life, regardless of how much of the car's own service life had already elapsed. Staff wanted the option, for a new driver taking over a used car, to shorten the new contract so it reflects the car's prior usage instead of counting from zero again.

## Decision
- **Scope:** `ContractKind.GABON_CAR` only. Mali's car and moto contracts are open-ended (no fixed day count, no total price), so there is nothing for this feature to shorten; they ignore it entirely.
- **A vehicle's used days are computed live**, never persisted as a running counter: `VehicleUsageService.usedDaysOf(vehicleId)` (`driver.application`, since it reads `vehicle_assignments` — the driver feature's own history table — and this avoids a new dependency from `contract` or `vehicle` into `driver`) sums `BillingCalendar.billableDaysBetween(assignedAt, endedAt)` across every **ended** assignment of that vehicle, ignoring any currently-open one. The result is capped at 1,248 (`BillingCalendar.CONTRACT_DAYS`): a vehicle cannot have "more than a lifetime" of prior usage.
- **Shortening the contract:** `ContractTerms.of(..., usedDays)` shortens the new contract's day count to `max(1, 1248 - usedDays)`, floored at 1 day (never below one billable day, never negative). The end date and total price are derived from that shortened count the same way as any other contract.
- **Opt-in, not automatic.** The new driver's contract still defaults to a fresh 1,248 days. A staff member with the new `vehicles:carry_over_days` permission (seeded to SUPER_ADMIN and ADMIN; assignable to any role, like the other optional-permission features) may explicitly choose to carry the days over — in the driver-creation wizard (step 4) and the "Affecter un véhicule" dialog, both of which call `GET /vehicles/{id}/usage` to show the vehicle's prior usage and expose a checkbox only when that number is greater than zero and the signed-in user holds the permission.
- **The permission gates the server, not just the UI.** `POST /contracts/preview` and the driver-assignment endpoints (`POST /drivers`, `POST /drivers/{id}/vehicle`) accept a `usedDays`/`carryOverUsedDays` input, but reject it with 403 unless the caller holds `vehicles:carry_over_days` — the frontend hiding the checkbox is for convenience only, never the security boundary.
- **No new audit action.** When a carried-over contract is opened, the existing `CONTRACT_CREATED` audit detail string gains a `", N jours repris"` suffix instead of a new action type, keeping the audit log from growing a one-off action for what is still fundamentally "a contract was created."
- **Display:** the driver's contract-progress view shows "Jours repris du véhicule : N" whenever the contract's `totalDays` is less than 1,248, computed as `1248 - totalDays` — no new column; the number is already implied by the contract's own shortened day count.

## Consequences
- A vehicle's usage figure is approximate at the margins: assignment timestamps are converted to local dates via `OffsetDateTime.toLocalDate()` rather than each row's own country timezone (see the implementation ledger's Task 1 ruling), so a figure right at a local midnight far from UTC could be off by one day. Not a concern for an informational, staff-decided number; worth revisiting only if staff come to treat it as exact.
- Changing a car on an *existing* active contract (ADR-0034) and a driver resuming a contract he kept without a car (`changeVehicle`) are unaffected: carry-over only ever applies when a brand new contract is opened (`ContractService.open`), never to an existing one.
- A vehicle's usage number can itself approach the 1,248 cap after several drivers; once capped, carrying it over opens a 1-day contract — intentionally never zero or negative days.

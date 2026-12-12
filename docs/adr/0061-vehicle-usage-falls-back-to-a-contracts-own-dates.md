# ADR-0061: A vehicle's used-days calculation falls back to a contract's own dates

- **Status:** Accepted
- **Date:** 2026-12-12

## Context
ADR-0055/0058's automatic day carry-over computes a vehicle's prior usage (`VehicleUsageService.usedDaysOf`)
only from `vehicle_assignments`, deliberately: it is the driver feature's own history table, and reading it
avoids a new dependency from `contract` or `vehicle` into `driver`.

This broke on V-018 (`LZ-158-AA`) and, it turned out, on every one of the 30 archive (`ANC-*`) contracts that
carry a real vehicle: `tools/legacy-migration`'s archive import writes the `contracts` row directly and never
creates a matching `vehicle_assignments` row for it. The vehicle's actual, documented service life (its
contract's own `start_date` to `ended_at`) was invisible to `usedDaysOf`, so the car looked brand new to
whichever driver came after the archived one — on V-018 this meant a brand-new driver's contract in
production was opened for 1,224 (and, before that gap was understood, would have opened for the full 1,248)
billable days instead of the correct ~1,140, after also missing ~85 days of real archived usage entirely.

## Decision
- **`usedDaysOf` now also counts a contract's own dates**, not only `vehicle_assignments`. For every
  non-`ACTIVE` contract returned by `ContractService.ofVehicle(vehicleId)` (already a public method, used by
  the vehicle page's contract history) with a non-null `endedAt`, its `[startDate, endedAt]` span is added
  to the same `Set<LocalDate>` the assignment rows populate, before Sundays are filtered and the total is
  capped at `BillingCalendar.CONTRACT_DAYS`.
- **This is a fallback, not a replacement.** In the normal assign/change flow (`DriverAssignmentService`),
  every contract creation or vehicle change already creates a matching `vehicle_assignments` row, so the
  contract's dates and the assignment's dates cover the same days and the `Set` simply de-duplicates them —
  no behavior changes for any vehicle whose whole history went through the normal flow.
- **It only matters when a contract exists with no assignment coverage at all** — today, exactly the
  legacy-archive import's 30 vehicles. A contract that changed cars mid-life (ADR-0034) is not at risk of
  being double- or mis-counted on its *other* car: a car change always creates its own
  `vehicle_assignments` row too, so that case is never the only source of truth for any vehicle's usage.
- **`driver.application` now depends on `contract.application`** (`ContractService`), the same direction
  `DriverAssignmentService` already uses elsewhere in this feature; `contract` gains no dependency on
  `driver`.
- **No change to the import tool.** The production import already ran and is not expected to run again for
  this batch; fixing `VehicleUsageService` itself protects every vehicle regardless of which path created
  its history (a future import, a data migration, a manual fix), rather than patching one script.

## Production data correction (2026-12-12)
Separately from the code fix, two things were corrected directly in the `exciting-spirit` production
database after this was found:
1. **Backfilled** a `vehicle_assignments` row for each of the 30 archive contracts that have a real vehicle
   and were missing one (`assigned_at` = the contract's `start_date`, `ended_at` = its `ended_at`), so every
   affected vehicle's history is complete going forward even without the code fallback.
2. **Corrected V-018's current contract** (`NDZ-00000056`, created 2026-12-11, zero payments made) from
   1,224 to the correct 1,140 billable days (`end_date` 2030-11-07 → 2030-08-01, `total_price` 28,140,500 →
   26,208,500 FCFA), reflecting the full, now-complete usage picture (the archived ~85 days plus the real
   accident-swap assignment's ~23 days).
3. **Deliberately left untouched:** every other already-open contract that silently got the full,
   un-shortened term because of this gap (roughly 19 of them). They have real payment history; correcting
   their `billable_days`/`end_date`/`total_price` retroactively is a separate, billing-impacting decision
   for the business, consistent with ADR-0059 treating those fields as fixed at signing rather than
   live-recomputed.

## Consequences
- Any vehicle whose history includes a contract written outside the normal assign/change flow now still
  gets correct carry-over, without staff having to notice or fix the gap by hand.
- `VehicleUsageServiceTest` gained a `ContractService` mock and three cases: the fallback firing with no
  assignment at all, an in-progress (`ACTIVE`) contract being ignored, and a day covered by both sources
  not being double-counted.
- The ~19 other active contracts still carrying an un-shortened term from this gap remain a known,
  undecided item (tracked in [docs/findings/architecture-findings.md](../findings/architecture-findings.md)).

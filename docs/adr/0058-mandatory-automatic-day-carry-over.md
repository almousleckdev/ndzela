# ADR-0058: Carrying a used vehicle's days over is automatic, not a staff choice

- **Status:** Accepted
- **Date:** 2026-12-11
- **Supersedes:** [ADR-0055](0055-carrying-a-used-vehicles-days-to-its-next-driver.md)

## Context
ADR-0055 made carrying a used `GABON_CAR` vehicle's already-elapsed billable days onto its next
driver's contract an opt-in staff decision, behind a checkbox and the `vehicles:carry_over_days`
permission (SUPER_ADMIN, ADMIN by default). In practice this meant: unless the checkbox was
ticked by someone holding that permission, a car that had already served one or more drivers
quietly opened a fresh 1,248-day contract for the next one, as if it were brand new. Staff hit
this directly: a used car's next driver got the full term and the full displayed rent-days, with
nothing wrong in the data, just an unticked box.

## Decision
- **Carrying over a used vehicle's elapsed days is now unconditional**, whenever a brand new
  `GABON_CAR` contract is opened (`DriverAssignmentService.assign`'s "no waiting contract" branch,
  reached from both driver creation and "Affecter un véhicule" for a driver with no active
  contract). `usage.usedDaysOf(vehicleId)` is always used; there is no flag that skips it.
- **No permission gates it.** `vehicles:carry_over_days` is no longer checked anywhere
  (`@PreAuthorize` on `POST /drivers`, `POST /drivers/{id}/vehicle` and `POST /contracts/preview`
  dropped the clause that required it). The permission itself is left seeded (removing a seeded
  permission needs its own migration and isn't needed for this fix); it is simply unused.
- **The `carryOverUsedDays` request field is now vestigial.** `CreateContractInput.carryOverUsedDays`
  and `AssignVehicleRequest.carryOverUsedDays` still exist (removing them would require every
  caller, in and out of this codebase, to stop sending them, which is a larger, separate cleanup)
  but are read by nothing; the server behaves identically whatever value they carry.
- **The frontend drops the checkbox entirely.** `VehicleUsageField` (the opt-in checkbox) is
  deleted. The driver-creation wizard's contract step and "Affecter un véhicule" both still call
  `GET /vehicles/{id}/usage` and show an informational line ("Ce véhicule a déjà été utilisé N
  jours ouvrés. Le nouveau contrat reprend automatiquement à partir du jour suivant.") whenever
  the vehicle's usage is greater than zero, and always pass that number into the preview and the
  creation request — nothing left for staff to decide.
- Everything else in ADR-0055 stands: Mali ignores this (open-ended, no fixed day count); usage is
  computed live, never persisted; the shortened count floors at 1 day; changing a car on an
  existing active contract is unaffected (still never carries anything, by design — the contract
  that continues keeps its own days).

## Consequences
- A staff member can no longer under- or over-apply this by forgetting a checkbox: every new
  `GABON_CAR` contract on a previously used vehicle is shortened correctly, every time, including
  when the same vehicle has already had several drivers in a row.
- `vehicles:carry_over_days` is dead weight in the permission catalogue until a future change
  removes it outright; `docs/auth/roles-and-permissions.md`'s `vehicles` row should be read with
  this ADR in mind.

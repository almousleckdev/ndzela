# ADR-0052: A new contract's start day is billable, prorated by signing time

- **Status:** Accepted
- **Date:** 2026-12-02

## Context
A driver's contract was signed after 12:00 noon. Staff expected the start day itself to owe a half rent (she worked half the day) and today to owe a full day, both payable immediately. The system instead followed the rule decided for every contract so far ([contracts.md](../business/contracts.md), decision #1; `payments-and-arrears.md`): the start day is never a rent day at all — the first billable day is "the day after the start." That is working as designed, not a bug, but the product owner no longer wants it: a contract's own start day should count.

## Decision
- **Going forward only**, a new contract's start day is billable day 1 of the 1,248. Signed before 12:00 (country timezone) → a full day. Signed at or after 12:00 → a half day, rounded to the nearest franc (the same rounding as the existing electricity-cut half-day incident). The deadline rule is unchanged (ADR-0038): still due the next day at 12:00, same as any other rent day.
- The contract's printed/stored **total price** reflects the half day when it applies, instead of a flat `daily rent × 1,248`.
- **Existing contracts are not retroactively changed.** `AccountCalculator` is pure and recomputes a contract's whole history on every read ("nothing is stored per day"); naively moving its first-rent-day rule would silently insert a newly-unpaid, years-overdue charge into every contract already running, corrupting arrears levels, suspensions and progress for every driver. So the old and new behaviour are **versioned per contract** with a persisted `contracts.start_day_billable` flag, decided once at creation and never recomputed differently later — the same pattern already used for `contracts.template_version`. Existing rows default to `false` (old rule, unchanged); every contract created from now on gets `true`.
- `BillingCalendar.endDate`/`billableDaysBetween` take this flag explicitly from every caller, so a contract's own end date and elapsed-day count always match the rule it was created under, including after a start-date correction ([ADR-0034](0034-change-car-and-start-date-on-an-active-contract.md)), which keeps the contract's existing flag rather than assuming one.

## Consequences
- A new contract's end date lands one day earlier than it would have under the old rule (the start day now counts as day 1 instead of being skipped).
- No data migration or backfill for contracts already in the system; staff must still record a manual correction for a contract signed before this shipped (as for the driver who reported this).
- Test fixtures that backdate a contract's `start_date` to simulate "N days late" must also set `start_day_billable = false`, or the simulated contract picks up an extra, unintended charge for its (backdated) start day.

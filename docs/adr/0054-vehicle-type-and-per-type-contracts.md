# ADR-0054: Vehicle type (car/moto) selects the contract shape, not the country alone

- **Status:** Accepted
- **Date:** 2026-12-03

## Context

Mali's fleet has two kinds of vehicle — cars and motos — each taken from SKYERS's own signed contract
documents (`documents/contract car.docx`, `documents/Contract moto.pdf`), and the two contracts are
materially different, not a cosmetic variant of one template:

- **Car:** day-to-day, tacitly renewed, no fixed end date; 20 000 FCFA/day, payable at the end of the day
  (no next-day grace); **no caution**; **no ownership transfer**; a 14-hour daily usage cap, 2 500 FCFA/hour
  past it.
- **Moto:** 3 950 FCFA/day; **23 700 FCFA caution**; rent due by 09:00 the next day; **ownership transfers to
  the driver after 18 consecutive months of unbroken payment**, and a break of 6 consecutive unpaid days
  voids the streak and ruptures the contract.

Before this change, `Contract.templateVersion` was copied once from `country.getContractTemplate()` — a
single string per country — and `BillingCalendar.CONTRACT_DAYS` (1 248 billable days) was a bare global
constant every contract used. Neither concept has a sensible value for Mali's two shapes at once: template
selection needs to depend on the **vehicle's type**, not the country alone, and the moto's "18 unbroken
months, reset on 6 unpaid days" is a running streak, not a smaller version of the fixed day count Gabon and
the Mali car both still use. Gabon's existing arrears deadline (D+1, noon) is also not Mali's: the car's own
text says "payable à la fin de la journée" (D+0, end of day) and the moto's says "avant 9h00" (D+1, 09:00).

## Decision

- **`vehicles.vehicle_type`** (`CAR`, `MOTO`; migration V77) is added to `Vehicle`, defaulting to `CAR` when
  omitted — Gabon's only kind today, so Gabon vehicles are unaffected. `VehicleRequest.vehicleType` is
  optional on the wire; the server, not the client, decides the default (`VehicleService`).
- **`ContractKind`** (`GABON_CAR`, `MALI_CAR`, `MALI_MOTO`) and **`ContractKinds.resolve(countryCode,
  vehicleType)`**/`.templateOf(kind)` replace the old country-only template lookup. `ContractService.open`
  and `.preview` resolve the kind once, from the vehicle actually being contracted, and every per-kind rule
  below branches on it. A contract's `templateVersion` (`GA-1`, `ML-CAR-1`, `ML-MOTO-1`) is fixed at creation
  and never recomputed differently later, the same pattern already used for `start_day_billable` (ADR-0052).
- **Financial shape** (`ContractService.termsOf`): Gabon car keeps the existing staff-entered, fixed-term
  deposit and `BillingCalendar.CONTRACT_DAYS`. Mali car and Mali moto are **open-ended** (`ContractTerms.openEnded`:
  no `endDate`, no `totalPrice`, no fixed `billableDays`) — the server, never the client, fixes the deposit:
  `BigDecimal.ZERO` for a car, `23 700` for a moto, regardless of what a request sends.
- **Arrears deadline** (`DeadlineRule`, one per kind, resolved from the contract's `templateVersion` in
  `AccountService`): Gabon car keeps D+1 12:00 (unchanged, ADR-0038). Mali moto is D+1 09:00. Mali car is
  D+0 24:00 (the day's own end, no grace). The unpaid-day levels (Rappel/Urgent/Suspendu) and the suspension
  job are the **same mechanism** for every kind, evaluated against each contract's own deadline — this
  reuses Gabon's existing ledger/arrears engine entirely (Approach A below), rather than a parallel
  implementation.
- **Moto ownership transfer** (`OwnershipTransferEvaluator`, pure functions; `contracts.ownership_streak_started_at`,
  migration V80): a running streak, tracked separately from the fixed day count the car contracts use.
  `ArrearsEvaluator` resets the streak to today whenever a Mali moto contract newly reaches RED (3+ unpaid
  days), and completes the contract with an ownership transfer once 18 calendar months have elapsed since
  the streak's start with no reset. A rupture (6+ consecutive unpaid days) terminates the contract outright,
  distinct from and prior to the streak-reset check.
- **Car overage charge** (`LedgerEntryType.OVERAGE`, migration V81; `PaymentService.recordOverage`): a new,
  independent ledger entry type recorded when staff records a payment with `hoursUsed > 14` on a Mali car
  contract — `(hoursUsed - 14) × 2 500 FCFA`. Deliberately **not** folded into the rent/arrears ledger as a
  rent charge: it is a one-off charge tied to a single day's reported usage, not a recurring due date with
  its own deadline and suspension consequence.
- **PDF templates** (`SkyersCarArticles`, `SkyersMotoArticles`; `ContractPdf.articles()` branches on
  `templateVersion`): each written from its own source document, in the same `PdfBlocks`/`ContractStyle`
  structure Gabon's `ContractArticles` already uses, with every data field sourced from the contract's own
  snapshot — never the sample documents' real names, phone numbers, plate, or VIN.
- **Frontend**: the vehicle form gains a Type selector (`CAR`/`MOTO`, default `CAR`), shown wherever other
  vehicle fields are shown; the driver wizard's contract step branches the deposit field by the selected
  vehicle's kind — editable for Gabon, fixed and read-only at 23 700 FCFA for a Mali moto, absent for a Mali
  car.

## Consequences

- Gabon is unaffected: `GABON_CAR` keeps every existing rule (fixed 1 248-day term, D+1 noon deadline,
  staff-entered deposit) exactly as before; every change above is additive, gated by `ContractKind`.
- A Mali contract's progress view has no fixed total to show (`totalPrice`/`remainingAmount` are `null`, not
  `0` — `0` would falsely claim nothing more is owed). The frontend renders this deliberately rather than as
  a blank or a false zero (Task 9 of the implementation plan).
- Rescheduling a late rent day to the end of the contract (ADR-0047) has no defined meaning for a contract
  with no end; it now refuses with `CONTRACT_HAS_NO_END` for an open-ended contract rather than crashing.
  Whether Mali needs an equivalent mechanic is still open, raised separately with the product owner.
- The car's 14-hour overage charge depends on staff (or, later, the driver app) reporting hours used at
  payment time; there is no independent usage-tracking mechanism yet. A payment recorded without
  `hoursUsed` simply never charges an overage, which is the safe default.

## Alternatives considered

**B. A separate contract domain per vehicle type** (its own entity, service, ledger wiring), rejected: it
would duplicate the arrears engine, ledger recording, and payment plumbing Gabon already proved out, for a
difference that is, functionally, a handful of parameters plus one new streak-tracking rule and one new
one-off charge type — not a different kind of money movement. Went with **A**: branch behaviour by vehicle
type inside the existing Contract/Ledger/Arrears code via a small per-(country, vehicleType) `ContractKind`,
reusing one ledger, one arrears job, one payment-recording path for every contract regardless of type.

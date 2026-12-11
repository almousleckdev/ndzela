# ADR-0059: A signed contract's daily rent can be corrected, forward-only

- **Status:** Accepted
- **Date:** 2026-12-11

## Context
A contract's daily rent is captured once, at signing: either the vehicle's own rate, or an explicit
override typed into the driver-creation wizard. Once the contract exists, every edit screen
(`"Modifier le chauffeur"`) shows that rent read-only — by design, a signed contract's terms do not
silently change. That immutability is correct, but it leaves no way to fix a genuine data-entry
mistake: a contract created with a vehicle whose own rent was wrong (for example a placeholder or test
rate left on the vehicle) locks in the wrong rent for the contract's entire 1 248-day term, with no
staff path to correct it short of editing the database by hand.

`AccountCalculator` (`payment/application/AccountCalculator.java`) prices every rent day — past and
future — from the contract's single, current `dailyRent`. A naive "just change the rent" fix would
retroactively recompute what every already-recorded day *should* have cost at the new rate, compared
against what was actually paid at the old (wrong) one: raising the rent could manufacture arrears on
days genuinely settled; lowering it could manufacture credit that was never paid in. Money correctness
rules out that shape of fix.

## Decision
- **The correction is forward-only.** It never touches a day already recorded before today: that day
  keeps pricing at the rent that was actually in force when it happened, and its paid/late/unpaid
  status does not change. Only today's billable day and every day after it use the corrected rent.
- **Mechanism:** correcting a contract's rent sets `dailyRent` to the new value and remembers the old
  one on two new nullable columns, `rent_before_correction` and `rent_corrected_from` (today's date, in
  the country's own timezone, decided server-side — never a client-supplied date).
  `AccountCalculator.rentOf` prices a day before `rentCorrectedFrom` at `rentBeforeCorrection`, and a
  day on or after it at the (now current) `dailyRent`. A contract is corrected at most once at a time:
  a second correction simply moves the boundary again, capturing whatever rent was current right
  before it — the days before the new boundary already priced correctly under the previous correction.
- **Scope:** only `dailyRent` and the two correction columns change. `totalPrice`, `billableDays` and
  `endDate` are left as they were at signing (the same precedent `amend` already sets for a deposit
  change) — they stay an approximate, printed-contract figure, not a live-recomputed one.
- **New permission `contracts:correct_rent`** (SUPER_ADMIN, ADMIN only; assignable to any role), on
  `PUT /drivers/{id}/contract/rent`, deliberately separate from `contracts:update` (which only amends
  the deposit): correcting a signed contract's rent is rarer and more sensitive than that.
- **Frontend:** a "Corriger le loyer" button (gated by the permission) opens a small dialog showing the
  current rent and a plain-language forward-only warning, entirely separate from the driver-edit
  wizard's read-only contract step, which is unchanged.

## Consequences
- A wrong rent entered at contract creation can now be fixed without editing the database, and without
  disturbing a single day of history already recorded.
- The contract's displayed `totalPrice` can drift from "rent × billable days" once a correction has
  happened partway through the term, exactly as a deposit `amend` already lets `totalPrice` drift from
  "rent × days" when the deposit alone changes; neither is recomputed live.
- `rent_before_correction` / `rent_corrected_from` answer "was this contract's rent ever corrected,
  and from when" for support and audit purposes, alongside the existing `CONTRACT_RENT_CORRECTED`
  audit entry.

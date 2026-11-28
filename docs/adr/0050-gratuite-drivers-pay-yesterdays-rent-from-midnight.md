# ADR-0050: Gratuité drivers may pay yesterday's rent on the free day, and must to charge free

**Status:** Accepted · **Date:** 2026-11-28 · **Amends:** [ADR-0040](0040-only-late-rent-is-shown-and-payable.md), [ADR-0048](0048-free-sunday-charging-for-selected-drivers.md)

**Context.** ADR-0049 opened the free window at Sunday 00:00. Saturday's rent is only late at Sunday 12:00 (ADR-0038), so a driver who had not paid it could charge free before noon, and ADR-0040 offered them no way to pay it in the app before it was late.

**Decision.**
1. **Who:** an active driver whose agreement is `ACTIVE` and covers today, on the weekday of the country's free window. Nobody else changes.
2. **What is offered:** the rent of earlier days that is unpaid and not late yet (`OpenRent.ofEarlierDays`; on Sunday morning, Saturday's), from 00:00. Today's rent is never included. It is one extra choice after the late-day options, added after the "everything from 3 late days" rule, so it never forces a driver to pay more late days than before. It is always "pay everything", so it is not offered when staff limited the driver to chosen days that leave late rent unpaid. The driver must also still be linked to a Zella account. `settleBy` is the oldest late day's deadline, otherwise the open day's.
3. **Free charge:** eligibility answers `RENT_TO_PAY` while that rent is unpaid. A late day still answers `UNPAID_DAYS` first.
4. **Unchanged:** the deadline, late counts, penalties, levels, suspension and the staff screens.
5. **Driver app:** `GET /driver/account` adds `unlocksFreeCharge`; the app then says that paying unlocks the free charge. Older app versions already show the open rent and can pay it, without that sentence.
6. **Receipts:** a payment settled oldest first now also lists the open days it covered.
7. **Chosen days and the amount received (bug fixed with this ADR):** chosen days are recorded only when the money received equals their cost; otherwise the money actually received is settled oldest first. Before, a smaller confirmed amount was recorded as the full cost of the chosen days.

8. **An active contract is required.** A driver with no active contract (none yet, terminated or completed) answers `NO_ACTIVE_CONTRACT`. Before, no contract counted as zero unpaid days.

**Consequences.** (+) Drivers can pay at midnight and charge free the same night. (-) The `payment` module asks free charging through the `OpenRentRule` interface it owns, because free charging already depends on payment. Zella needs no rule: it passes the new reason through; its app and dashboard need the label.

# Payments and arrears (impayés)

**Status: Built for Gabon, phase 1 (2026-09-30): staff-recorded payments, ledger, arrears engine whose levels follow the number of unpaid days (1 reminder, 2 urgent, 3 or more suspension), email warnings, automatic suspension, and the Finance screens. PVit and the driver app come later. Rules below remain the reference.**

## As built (migration V15)

- **Ledger** `ledger_entries` (country-owned, **append-only: a database trigger refuses UPDATE and DELETE**): `PAYMENT` (credit), `REVERSAL` (cancels one payment or waiver, with a reason; unique per reversed row), `WAIVER` (rent forgiven by an administrator, with a reason, a credit that settles the oldest charges), `PENALTY` (charge, one per unpaid day, `UNIQUE (contract_id, business_day)`). Whole-FCFA amounts, `amount > 0`. A client `requestId` (unique per country) makes a double submit record one payment; the driver row is locked while recording, so simultaneous identical requests collapse to one.
- **Methods:** cash, Airtel Money, Moov Money, other (no bank transfer); a reference is required except for cash. **No backdating**: a payment is dated when it is recorded; a mistake is reversed and re-recorded. Recording needs an **active contract** (`NO_ACTIVE_CONTRACT`).
- **Nothing is stored per day.** `AccountCalculator` (pure) derives the account from the contract (start, end, rent), the leaves and the ledger at a given instant: rent days Monday to Saturday from the day after the start — **or from the start day itself, for contracts created from 2026-12-02 on, carrying a full or half rent by signing time** ([ADR-0052](../adr/0052-contract-start-day-is-billable-prorated-by-signing-time.md); which rule a contract follows is fixed at creation in `contracts.start_day_billable`, never recomputed differently later) — skipping leave days, each due **the next day at 12:00 in the country's timezone** (Monday's rent before Tuesday 12:00, Saturday's before Sunday 12:00; open for payment from its own day's 00:00, [ADR-0038](../adr/0038-rent-is-due-the-next-day-at-noon.md), which replaces ADR-0029); charges (rents and penalties) are settled **oldest first, whole charges only** by the net credits (payments and waivers not reversed); the rest of a partial payment stays as **credit**. Output: unpaid charges, overdue amount, credit, oldest unpaid deadline, level, per-day status (paid on time, paid late, unpaid) and the counts.
- **Levels** follow the **number of unpaid rent days** (changed 2026-10-14 to match the previous platform and the contract's sanctions table): 1 unpaid day = `YELLOW` (reminder), 2 = `DARK_YELLOW` (urgent), 3 or more = `RED` (suspension). `LATE` (under 24 h) is no longer produced. A rent day is unpaid once its deadline (D+1 12:00) has passed and the credits do not cover it. The level, overdue amount and "since" (the oldest unpaid deadline) are copied onto the driver row (`arrears_level`, `overdue_amount`, `overdue_since`) by the payment feature, so the Chauffeurs list filters "En retard" without the driver feature depending on payments.
- **Job** (`ArrearsJob`, every minute, `app.arrears.job-enabled`, `app.arrears.cron`): per active country, the tenant context set explicitly, per active contract in its own transaction (`ArrearsEvaluator`). Each step is recorded once per (contract, unpaid day, level) in `arrears_events` (`INSERT ... ON CONFLICT DO NOTHING`), so emails, notifications and the suspension never repeat, even with two servers. 1st unpaid day: warning email; 2nd: urgent email and the **penalty** (`countries.late_penalty`, **0 by default**, so no row is created until set); 3rd: email, **automatic suspension** of an active or inactive driver (reason "Impayés...", audited as DRIVER_SUSPENDED by `system`; a suspended or blocked driver is left alone) and a notification to the holders of `arrears:manage` ("bloquez le véhicule dans l'outil GPS"). Only one email per contract per run, for the highest new step.
- **Paying everything restores the driver** (changed 2026-11-11, [ADR-0033](../adr/0033-arrears-suspension-in-both-apps.md)): when the unpaid days reach zero, by payment or waiver, the next arrears run reactivates a driver suspended **for arrears** and the linked Zella account with them (audited `DRIVER_REACTIVATED` by `system`). A suspension made by staff, or a block, is never lifted by a payment, and a partial payment changes nothing. A payment reversed after the restore suspends the driver again. An administrator can still reactivate by hand (`drivers:suspend`) and grant a delay (waiver). At three unpaid days the linked Zella account is suspended too, through retried orders; see the ADR.
- **Screens:** Suivi paiements (day's collection, total overdue, tabs by level, record a payment), Gérer impayés (overdue drivers, oldest first, red alert banner, record a payment, grant a delay), Historique (ledger with filters, reversal, Excel or PDF export), a Paiements card on each driver (level, amount due, credit, on time / late / unpaid, the last week of days with the whole history one click away, last entries), "En retard" metric, tab and row colours on Chauffeurs, and the dashboard's Paiements card.
- **Permissions:** `payments:read` (all finance roles and VIEWER), `payments:create` (GESTIONNAIRE, CAISSIER, SUPER_ADMIN), `payments:reverse` and `payments:export` (ADMIN, SUPER_ADMIN; export also COMPTABLE), `arrears:manage` (ADMIN, SUPER_ADMIN).
- **API:** `GET /payments/accounts?filter=&q=`, `GET /payments/accounts/{driverId}`, `GET /payments/summary`, `GET /payments/history`, `GET /payments/export`, `POST /payments` (an `amount`, or `days` to pay), `POST /payments/{id}/reverse`, `POST /arrears/waivers`. Audit: `PAYMENT_RECORDED`, `PAYMENT_REVERSED`, `ARREARS_WAIVED`, `ARREARS_LEVEL_REACHED`, `PAYMENTS_EXPORTED`.
- **Not in this round:** the caution (deposit refund or retention), unpaid rent on contracts ended by a vehicle removal (the job tracks active contracts only), PVit and driver-app payments, the restricted session of a suspended driver, the inactivity alert. (PVit, driver-app payments and the restricted session were built later; see item 5 of Still open.)

## Daily rent

- Amount: the car's daily rent (sample: **23 000 FCFA**), due **Monday to Saturday**; **Sunday is not billed** ([contracts.md](contracts.md)).
- **Deadline is now per contract kind, not one constant** (see
  [ADR-0054](../adr/0054-vehicle-type-and-per-type-contracts.md)):
  - **Gabon (car):** before 12:00 (noon) of the next day — **D+1 12:00** (Monday's rent before Tuesday 12:00;
    Saturday's before Sunday 12:00), country timezone Africa/Libreville ([ADR-0038](../adr/0038-rent-is-due-the-next-day-at-noon.md)).
  - **Mali moto:** before 09:00 the next day — **D+1 09:00**, country timezone Africa/Bamako.
  - **Mali car:** by the end of the same day — **D+0 24:00**, no next-day grace.
  Unpaid after the contract's own deadline = **impayé**. The unpaid-day levels (Rappel/Urgent/Suspendu) and
  the suspension job are the same mechanism for every kind, evaluated against each contract's own deadline.
- Payment platform in the contract: **my-ndzela** (the driver app). Charging electricity is **not** included ([ocpp-integration.md](ocpp-integration.md)).

## How drivers and staff pay (Decided)

| Channel | Decision |
| --- | --- |
| Driver in the app (later phase) | Mobile money: **Gabon: Airtel Money, Moov Money Gabon** (via PVit); Mali (later): Orange Money, Moov Money Mali. |
| Integration | Through an **aggregator**. **Gabon: PVit** (Decided). The Mali aggregator is decided later. |
| Merchant accounts and fees | **NDZELA holds the merchant accounts; the driver pays the aggregator's fees** (Decided). The fee is shown to the driver and recorded as its own ledger line, separate from the rent (fee rate per provider: Open, needed with the payment integration). |
| Staff | **Cash and other manual payments** can also be recorded (Decided), by staff holding the payment permissions (caissier/gestionnaire; matrix Open). |

**Phasing (Decided scope: backend and admin first, Gabon only).** The driver app comes later, so in the first phase payments are **recorded by staff** (cash and manual). The PVit integration and in-app payment come with the driver app. The ledger and arrears engine are built in the first phase so that the later channels plug into them.

Every payment is a **ledger row** (append-only, exact decimal amounts, country currency). A mobile-money payment is confirmed by the aggregator's callback/webhook, never by the app ([mobile](../mobile/architecture.md)). A cash payment is recorded with who, when and amount, and is audited.

## Settlement of arrears (Decided)

Payments settle **whole daily rents, oldest first** ([ADR-0021](../adr/0021-day-based-rent-payments-and-receipts.md)). **In the driver app:** with fewer than 3 **late** days the driver chooses how many days to pay (1..N, the oldest first, never skipping a day; yesterday's rent and today's open day can be part of N); with **3 or more late** days all of them must be paid in one payment, unless staff with `drivers:partial_payment` picked the late days this driver may pay alone ([ADR-0041](../adr/0041-contract-closing-and-partial-payment-exception.md)); staff can revoke those days at any time. Days still open (not yet past their 12:00) never count toward the 3, and the app's late-day count and lock use late days only (2026-11-16, ADR-0039). The server computes the options and the amount (a day's price is its rent plus its penalty, minus credit already held); the app sends only a number of days. The **penalty** (day 2) is settled together with its day. A payment below one daily rent is accepted and kept as **credit** that counts once it reaches a full day (Decided). Staff-recorded payments record what was received, and **staff may choose the days** a payment pays (2026-11-16, [ADR-0037](../adr/0037-staff-payments-may-choose-the-days.md)): in Encaisser they tick any unpaid day, including old ones and skipping older ones; the server computes the amount (rent plus penalty of each day) and refuses a day that is paid, future, a Sunday or a leave day (`DAY_NOT_PAYABLE`). Those days are settled at the payment's time; other payments still settle the rest oldest first; a reversal makes the days unpaid again. The free amount stays for partial payments and credit.

**Which day a payment paid.** Each recorded payment freezes the days (and penalties) it settled in `ledger_entry_days` (V35, append-only), computed at that instant. Example: Monday and Tuesday are unpaid, the driver pays one day on Wednesday at 11:05: the snapshot says Monday, the receipt reads "Loyer du lundi … payé le mercredi … à 11:05", the history and the driver card show Monday paid at 11:05 and Tuesday unpaid. A reversal later changes balances, never an issued receipt. Days are allocated from the amount PVit **confirmed**, not the amount asked; a shortfall is credit and is audited `PAYMENT_UNDERPAID`.

**The payment week.** The week's rents (Monday to Saturday) are due by **Sunday 12:00** (Saturday's deadline). `weekClosesAt` and `weekSettled` are exposed on the account; the app warns from Friday, the driver card shows "Semaine réglée / non réglée". Nothing new blocks a driver.

**Receipt.** One server-drawn ticket-style PDF (80 mm wide) per confirmed or recorded payment: company, number, date and time, driver, contract, operator, masked phone, transaction, a line per rent day with the exact payment time, penalties, credit kept, fee, total, a QR code that opens the receipt's public page on the website ([ADR-0030](../adr/0030-receipt-qr-opens-a-public-payment-page.md)). **No RCCM.** Staff download it from the Transactions table ("Reçu"); a reversed payment's receipt says ANNULÉ.

**Former riders** are the archived (`ARCHIVED`) drivers (ADR-0046: an inactive driver is paused, not gone): Chauffeurs has the tabs Actuels, Inactifs (`INACTIVE`) and Archivés (`ARCHIVED`), and the Transactions table a Chauffeurs filter (`scope=CURRENT|FORMER`).

## Escalation (Decided; reconciled with the contract on 2026-10-14)

**The level follows the number of unpaid days, as on the previous platform's "Gestion des impayés" screen:** 1 unpaid day = **Rappel** (yellow row, reminder e-mail); 2 = **Urgent** (red row, urgent e-mail; a penalty applies to a day unpaid for more than 48 h when the country sets one); 3 or more = **Suspendu** (deep red row, e-mail, the driver is **suspended automatically**, staff are notified to block the vehicle in the GPS tool). Warnings go by **e-mail and in-app notification** (no SMS). Each step is recorded **once** per contract, rent day and level: the day that made the count reach 1, 2 and 3.

This is the contract's article 7 by day (the earlier 24/48/72-hour timing is dropped):

| Contract | Consequence in the contract | Level |
| --- | --- | --- |
| Day 1 unpaid | Warning by notification | Rappel (yellow) |
| Day 2 unpaid | **Urgent reminder + penalty** | Urgent (red) |
| Day 3 unpaid or more | **Remote blocking of the vehicle**; NDZELA may keep the deposit and recover the car; unblocking only after full settlement | Suspendu (deep red), account suspended |

Decided: the suspension is **automatic and enforced by the backend**; a suspended driver only reaches the payment flow; the admin driver-list colours come from the same server-side state.

### Rent awaiting its deadline (2026-10-14, ADR-0019 addendum)
Yesterday's rent is *awaiting* until its deadline (12:00). It is shown in "À régler avant midi" and counted in "À recouvrer (hier inclus)" but does not change the level. Riders who will reach 3 unpaid days at noon are counted as *at risk* and announced by a banner. The list is sorted by unpaid days, most first; archived (`INACTIVE`) riders are excluded. The job runs every minute and the pages refresh every 15 s.

### Decisions from the latest answers

- **Clock (Decided):** the rent of day D is due **D+1 at 12:00** (changed 2026-11-16, ADR-0038) and can be paid from D 00:00 (Gabon: Africa/Libreville). Rents are due **Monday to Saturday**; Sunday is not a payment or billing day. Levels follow the number of unpaid days once their deadline has passed (ADR-0019): **1st yellow + warning, 2nd dark yellow + urgent reminder + penalty, 3rd red/urgent** with automatic **suspension**.
- **Penalty:** the driver must pay it and must pay every day. **Amount or formula: not provided yet.** Modelled as a per-country configurable value, default 0 until the product owner sets it.
- **Who lifts a suspension or grants a delay:** the **ADMIN** role (Decided), with SUPER_ADMIN.
- **Warnings:** push and email. Until the driver app exists only **email** can be sent.

### Still open

1. **Saturday's rent is due Sunday 12:00** (Decided 2026-11-16, ADR-0038): the rule is the same every day (due before 12:00 the next day); Sunday itself carries no rent. The week stays open until **Sunday 12:00, the last warning**, which is Saturday's deadline; Monday starts a new week. The deadline calendar is configurable per country.
2. **Penalty**: amount **to be provided later**; a per-country setting, **default 0** (Decided).
3. **Remote vehicle blocking and GPS** (cars have a GPS and a remote-blocking box): **out of this platform for now** (Decided). The dashboard raises a clear **"block the car" alert** at the 3rd unpaid day; staff block the car in the GPS supplier's own tool. A later integration with the supplier is possible.
4. **Inactivity clause** (6 consecutive inactive days: NDZELA may recover the car): **Proposed** an alert for staff only.
5. **Suspended driver experience** (built): a driver with `DRIVER_LOCK_AFTER_UNPAID_DAYS` (3) or more unpaid days, or a suspended one, still signs in; `/account` says `locked` and `suspended`, and the session loses the contract and vehicle routes (403). The driver app then shows only the payment form, the whole arrears at once, sign-out and the message to support ([mobile architecture](../mobile/architecture.md)). Profile, documents and support routes stay reachable on the server; hiding them is the app's job. After everything is paid the lock lifts at once and an arrears suspension is lifted by the next arrears run (every minute).

## Backend constraints (binding once built)

- Arrears state and level are **computed on the server** by a scheduled job per country (timezone-aware, Monday-Saturday calendar, noon deadline) and derived consistently for the admin list and the app; the job sets the tenant context explicitly ([multi-tenancy](../multi-tenancy/multi-tenancy.md) rule 8).
- Each escalation step is **idempotent** (never send the same warning twice), produces a notification (push + email) and an **audit record**.
- Sign-in of a suspended driver returns a **restricted session** limited to the payment flow, not a generic rejection.
- Money: exact decimals/minor units with the country's currency; a payment or reversal is always a new ledger row.

**Driver app, Accueil.** "Paiements de la semaine" lists the confirmed payments of the current week, Monday 00:00 to Sunday 12:00 (the last warning), with the week's total; Monday starts a new week.

**Historique (dashboard).** The Transactions tab lists the **successful** payments by default; the failed and pending attempts are counted above the table ("5 tentatives échouées") and shown with the Statut filter (Réussis, Échoués, En attente, Annulés, Tous). Each driver name opens his own history page (`/finance/history/{driverId}`: level, amount due, credit, on-time / late / unpaid counts, then his payments, with the same filter); `GET /payments/transactions` takes an optional `driverId` for it.

**Total encaissé (2026-11-16).** Finance > "Total encaissé" (`earnings:read`: SUPER_ADMIN, ADMIN, COMPTABLE) shows everything collected since the start over a chosen period: **collected** (payments that were not reversed), the **provider fees** on their own line, the **net**, the split between **current and former drivers** (former = archived, status INACTIVE), a month-by-month table in the country's time zone (UTC for a super admin without a chosen country), and a per-driver table with the total paid, the contract and the last payment. It exports to Excel or PDF. Charging income is not in this total (it stays on the charging page), and the money kept aside during the legacy import is not in the ledger, so it is not counted until staff decide what to do with it.


**Pauses and rescheduling (2026-11-19).** No rent is charged while a driver is inactive or has no car ([ADR-0046](../adr/0046-pauses-keep-the-contract.md)). Staff with `payments:reschedule_days` can push late days to working days after the contract end instead of cancelling them ([ADR-0047](../adr/0047-rescheduling-late-rent-days.md)).

**Free Sunday charge (2026-11-22, [ADR-0048](../adr/0048-free-sunday-charging-for-selected-drivers.md)).** A driver with an active free-charging agreement may start one free charge on the free day, inside the country's free window (default: the whole Sunday, 00:00 to 23:59; staff change the day and times in the dashboard, [ADR-0049](../adr/0049-free-window-is-a-country-setting.md)), only with **zero unpaid days at that moment**, computed live from the ledger (not the cached `drivers.unpaid_days`), and yesterday's rent must also be paid even before it is late (Saturday's, due Sunday 12:00): while it is unpaid the answer is `RENT_TO_PAY`, and from 00:00 on the free day the driver app offers it to these drivers only ([ADR-0050](../adr/0050-gratuite-drivers-pay-yesterdays-rent-from-midnight.md), an exception to ADR-0040). One unpaid (late) day gives `UNPAID_DAYS`; a driver suspended at three (ADR-0033) gives `DRIVER_SUSPENDED` until everything is paid and the next arrears run restores them. A driver without an active contract (also a completed one) gets `NO_ACTIVE_CONTRACT`. Any driver who is not `ACTIVE` gets the same `DRIVER_SUSPENDED`: blocked, paused (`INACTIVE`, ADR-0046) and resigned (`ARCHIVED`) drivers never charge free, even with an active agreement. Free charges never enter rent, credit or arrears.

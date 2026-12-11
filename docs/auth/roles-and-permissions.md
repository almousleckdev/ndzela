# Roles and permissions

Source of truth for the catalogue: Flyway migrations (`V1`, `V3`, `V4`, `V6`). The frontend mirror is `dashboard/src/features/access/lib/permissions.ts`
(manual sync, see findings). Roles are **shared across all countries** (Decided): the user's country, not the role, limits the data.

## Permission catalogue (Implemented)

| Resource | Actions | Backing feature today |
| --- | --- | --- |
| `users` | read, create, update, deactivate, lock, delete, export | Implemented (`export` : SUPER_ADMIN, ADMIN) |
| `users` (credentials) | credentials | Implemented, V85 (2026-12-11, [ADR-0057](../adr/0057-staff-temporary-password-and-forced-change.md)). `users:credentials` (SUPER_ADMIN only by default; assignable to any role) lets an admin set a temporary password for a staff account (`POST /users/{id}/password-reset`); the account must change it at its next sign-in, continuing into the normal 2FA flow unchanged. |
| `roles` | read, create, update, delete | Implemented |
| `transactions` | read, create, approve, cancel | **Seeded only** (no module yet) |
| `accounts` | read, create, update | **Seeded only** |
| `cash` | operate | **Seeded only** |
| `reports` | read, export | **Seeded only** |
| `audit` | read, export | Implemented, V84 (2026-12-11), V86 (2026-12-11). Default: SUPER_ADMIN and ADMIN; the super admin can grant either permission to any other role from `/roles`. Recording a `PAGE_VIEWED` entry (`POST /audit/page-views`) needs no permission, only authentication — same as any other audited write; `audit:read` still gates who can see the log. |
| `vehicles` | read, create, update, delete | Implemented (GESTIONNAIRE all four; ADMIN, COMPTABLE, VIEWER read) |
| `drivers` (purge), `incidents` (declare) | purge, declare | Implemented, V55 (SUPER_ADMIN, ADMIN; assignable to any role). `drivers:purge` erases a driver with their money; `incidents:declare` declares and cancels half days and stops. |
| `drivers` (credentials), `earnings` | drivers: credentials; earnings: read | Implemented, V58 (2026-11-16, [ADR-0036](../adr/0036-admin-sets-a-temporary-driver-password.md)). `drivers:credentials` (SUPER_ADMIN, ADMIN) changes a driver's email and phone and sets a temporary password; `earnings:read` (SUPER_ADMIN, ADMIN, COMPTABLE) opens the "Total encaissé" page and its export. |
| `payments`, `arrears` | payments: read, create, reverse, export; arrears: read, manage | Implemented (read: finance roles and VIEWER; create: GESTIONNAIRE, CAISSIER; reverse and export: ADMIN, export also COMPTABLE; arrears:manage: ADMIN). `payments:export` also gates `GET /payments/accounts/export` (the Progression/Arrears accounts view), separate from the transaction-history export. `arrears:read`, added V84 (2026-12-11), is a separate, independently grantable permission from `payments:read` — seeded to every role that already held `payments:read` — and unlocks only the arrears-flavored filters (`LATE`, `AWAITING`, `YELLOW`, `DARK_YELLOW`, `RED`) on `GET /payments/accounts`, enforced in `PaymentController.accounts` since the two pages share one endpoint. |
| `charging` | read, create, reverse, export, manage | Implemented (read: finance roles and VIEWER; create: GESTIONNAIRE, CAISSIER; reverse: ADMIN; export: ADMIN, COMPTABLE; manage stations: GESTIONNAIRE, ADMIN) |
| `contracts` | read, print, update | Implemented (GESTIONNAIRE, ADMIN, COMPTABLE: read and print; VIEWER: read; GESTIONNAIRE and ADMIN also update) |
| `drivers` | read, create, update, suspend, block, export, delete, unlock | Implemented (GESTIONNAIRE: read, create, update, delete; ADMIN: read, suspend, block, unlock; COMPTABLE, VIEWER read). `unlock` clears a login-attempt lockout only, never the `DriverStatus` set by suspend/block. |
| `contracts` (terminate), `drivers` (partial_payment) | contracts: terminate; drivers: partial_payment | Implemented, V62 (2026-11-17, [ADR-0041](../adr/0041-contract-closing-and-partial-payment-exception.md)). `contracts:terminate` (SUPER_ADMIN, GESTIONNAIRE) closes a contract (with `drivers:update`), only when no late rent is owed. `drivers:partial_payment` (SUPER_ADMIN, ADMIN) lets staff choose which late days a driver with 3 or more late days may pay alone in the app (and take them back). Both are assignable to any role. |
| `free_charging` | read, manage | Implemented, V72 (2026-11-22, [ADR-0048](../adr/0048-free-sunday-charging-for-selected-drivers.md)). `free_charging:read` (SUPER_ADMIN, ADMIN, GESTIONNAIRE, COMPTABLE, VIEWER) lists the free Sunday charging agreements; `free_charging:manage` (SUPER_ADMIN, ADMIN) creates, edits, suspends, resumes and revokes them and, from V74 ([ADR-0049](../adr/0049-free-window-is-a-country-setting.md)), changes the free window (day and times) of the country. Mirrored in `features/access/lib/permissions.ts` (`FREE_CHARGING_READ`, `FREE_CHARGING_MANAGE`); the dashboard page `/free-charging` uses them. |
| `payments` (reschedule_days) | reschedule_days | Implemented, V70 (2026-11-19, [ADR-0047](../adr/0047-rescheduling-late-rent-days.md)). `payments:reschedule_days` (SUPER_ADMIN, ADMIN) pushes late rent days to the end of the contract. |
| `payments` (cancel_days) | cancel_days | Implemented, V66 (2026-11-18, [ADR-0043](../adr/0043-cancelled-rent-days.md)). `payments:cancel_days` (SUPER_ADMIN, ADMIN) cancels rent days a driver does not owe. |
| `drivers` (archive) | archive | Implemented, V65 (2026-11-17, [ADR-0042](../adr/0042-resigned-drivers-are-archived.md)). `drivers:archive` (SUPER_ADMIN, ADMIN) archives a driver who resigned. |
| `training_centers` | manage | Implemented (GESTIONNAIRE) |
| `vehicles` (carry_over_days) | carry_over_days | **Unused**, V82 (2026-12-10). Shortening a new driver's Gabon car contract by the vehicle's already-elapsed billable days is now automatic for every new contract, not a permission-gated choice ([ADR-0058](../adr/0058-mandatory-automatic-day-carry-over.md), superseding [ADR-0055](../adr/0055-carrying-a-used-vehicles-days-to-its-next-driver.md)). The permission is still seeded (SUPER_ADMIN, ADMIN) but no endpoint checks it anymore; removing it from the catalogue is a separate cleanup. |
| `contracts` (correct_rent) | correct_rent | Implemented, V87 (2026-12-11, [ADR-0059](../adr/0059-forward-only-contract-rent-correction.md)). `contracts:correct_rent` (SUPER_ADMIN, ADMIN) fixes a signed contract's daily rent when it was entered wrong at creation, on `PUT /drivers/{id}/contract/rent`. Forward-only: every day already recorded before today keeps its old rent and its paid/unpaid status; only today and later use the corrected one. |
| `finance_stats` | read | Implemented, V88 (2026-12-11). `finance_stats:read` separately gates the "today/yesterday/this week/this month" revenue and energy summary band on `GET /charging/sessions/summary` and `GET /payments/summary` (the latter shared by Suivi paiements and Gérer impayés, including that page's suspension-count alert banners, which read from the same response) — required *in addition to* `charging:read`/`payments:read`. Seeded wherever a role already held `charging:read`, `payments:read` or `arrears:read` (mirrors how `arrears:read` itself was split out of `payments:read` in V84), so no role lost access it already had; assignable or revocable per role from `/roles` going forward. Without it, the rest of each page (the data table, filters, exports, actions) is unaffected; only the summary figures are hidden. |
| `countries` | read | Implemented (granted to every role by migration V7; lists countries for the super admin's selector) |
| `dashboard` | read | Implemented, V84 (2026-12-11). Granted to every seeded role by default; gates `/` (the home page). |

`users`/`roles` are the **administrative resources** subject to anti-escalation in `AccessPolicy`.

## Seeded roles (Implemented)

| Role | Intent | Permissions |
| --- | --- | --- |
| `SUPER_ADMIN` | Seeded as global, all permissions, protected (cannot be edited or deleted) | all |
| `ADMIN` | Manages people, not money | users: read, create, update, deactivate, lock, delete, export; roles: read; drivers: suspend, block, unlock; payments: read, reverse, export; arrears: read; dashboard: read |
| `GESTIONNAIRE` | Manager of money movement | transactions: read, create, approve, cancel; accounts: read, create, update; reports: read, export; users: read; dashboard: read |
| `COMPTABLE` | Accountant, cannot move money | transactions: read; accounts: read, update; reports: read, export; dashboard: read |
| `CAISSIER` | Cashier | transactions: read, create; cash: operate; dashboard: read |
| `VIEWER` | Read-only | users, roles, transactions, accounts, reports: read; dashboard: read |

Role names are `UPPER_SNAKE_CASE` (`^[A-Z][A-Z0-9_]{2,49}$`, same rule on backend and frontend). Custom roles can be created by holders of `roles:create`.

Being global, or scoped to several countries, is independent of role ([ADR-0023](../adr/0023-multi-country-staff.md)): any role may be assigned that way, not only `SUPER_ADMIN` — only `SUPER_ADMIN` is seeded global by default.

## Procedure to add or change a permission

1. New Flyway migration inserting into `permissions` (`ON CONFLICT (name) DO NOTHING`) and, if needed, `role_permissions`. `SUPER_ADMIN` must always end up with **all** permissions.
   Never edit an applied migration.
2. Guard the endpoint with `@PreAuthorize`.
3. Add the constant, label and group in the frontend `permissions.ts` (resource labels, action labels, ordering).
4. Update this document. If it is a new administrative resource, add it to `AccessPolicy.ADMINISTRATIVE_RESOURCES` (backend) and the frontend list.
5. Add or extend tests (see [testing](../testing/strategy.md)).

## Planned (Proposed names, role matrix Open)

| Resource | Actions |
| --- | --- |
| `contracts` | read, create, update, terminate, print |
| `payments` | read, record (manual), reverse |
| `countries` | create, update (super admin, when a second country is onboarded; `read` already exists) |

Decided assignments: **GESTIONNAIRE** creates, edits and deletes drivers, vehicles and contracts and manages the training-centre list; **ADMIN** suspends and reactivates drivers and lifts arrears suspensions. Driver-facing capabilities are **not** staff permissions ([ADR-0008](../adr/0008-driver-accounts-separate-from-staff.md)). The product owner must confirm the role matrix per module before implementation.

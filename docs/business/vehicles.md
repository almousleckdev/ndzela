# Vehicles (company cars)

**Status: Implemented (2026-09-30)** with the decisions below: `vehicle` feature, migration `V10`, screen "Véhicules" (status tabs with counts, search, two-step add form ending with the Récapitulatif, edit, a three-dots menu with the status changes, delete). The company owns every car; a car is registered once, then assigned to a driver through a contract.

## Adding a car: fields

`*` = required as stated by the product owner.

| Field (UI label, French) | Notes |
| --- | --- |
| Numéro du véhicule * | Internal fleet number (sample contract: `NDZELA V-037`). **Unique** (per country). |
| Marque * | Brand (e.g. Dongfeng). Required (Decided). |
| Modèle * | |
| Année * | Model year. Range validation **Open**. |
| Immatriculation * | Registration plate (sample: `MA-937-AA`). **Unique** (per country). |
| Couleur * | |
| Prix d'achat (FCFA) * | Purchase price; money type, never floating point ([database](../database/database.md)). |
| Loyer journalier (FCFA) * | Daily rent of this car (sample: 23 000). **A contract cannot override it.** |
| N° de série (VIN) | **Added** (Decided): optional, printed in the contract ("Non renseigné" when empty). |
| Type * | **Added**: `CAR` or `MOTO` (migration V77). Defaults to `CAR` when omitted — the only kind Gabon has today. Mali is the only country with both kinds; the type is what selects the vehicle's contract shape (see [ADR-0054](../adr/0054-vehicle-type-and-per-type-contracts.md)), not the country alone. |

At the end of the form a **Récapitulatif** shows all the entered details before saving.

## Rules

- A car belongs to one country (tenant-owned) and can only be assigned to a driver of the same country.
- Only cars whose status is `AVAILABLE` (not assigned, not out of service) appear in the driver wizard's "Véhicule à assigner" list.
- A car is assigned to **at most one active contract at a time**, and a driver has at most one contract (Decided).
- **Statuses (Decided enum):** `AVAILABLE`, `ASSIGNED`, `IN_MAINTENANCE`, `ACCIDENT`, `SUSPENDED`, `OUT_OF_SERVICE` (migration V12). **Every status other than `AVAILABLE` requires a reason** (`REASON_REQUIRED`), stored in `status_reason`, shown in the list and written to the audit trail; going back to `AVAILABLE` clears it. An assigned car changes status only after the driver is removed from it.
- **Screens (2026-09-30):** metrics Total, Disponibles, Loués (the label "Loué" is `ASSIGNED`); tabs Disponible, Loué, Maintenance, Hors service, Accident, Suspendu; Exporter (Excel or PDF, `vehicles:export`, audited); an eye icon opens `/vehicles/{id}` with the details, the current driver (`GET /vehicles/{id}/driver`) and the status change with reason.
- **Form (Decided):** the year is a plain numeric field (1990 to next year); the colour is a colour picker with common swatches (stored as a hex value, older text values still display). Assignment moves `AVAILABLE` to `ASSIGNED`; the end of a contract returns it to `AVAILABLE` or hands it over (ownership transfer, **Open**).
- The contract lists equipment supplied with the car (branding, LED roof screen, GPS, remote blocking, charging cable, charging access card); whether equipment is stored per car is **Open** (Proposed: a fixed equipment list in the country's contract template).
- Cars with contract history are never hard-deleted.
- A Gabon car's prior service with an earlier driver can shorten the next (different driver's) contract, if staff opt in: [ADR-0055](../adr/0055-carrying-a-used-vehicles-days-to-its-next-driver.md).

## Permissions (Proposed)

`vehicles:read`, `vehicles:create`, `vehicles:update`, `vehicles:delete`. **Gestionnaire** manages vehicles (Decided). `vehicles:carry_over_days` (SUPER_ADMIN, ADMIN by default, assignable to any role) lets staff carry a used car's elapsed days onto its next driver's contract ([ADR-0055](../adr/0055-carrying-a-used-vehicles-days-to-its-next-driver.md)).

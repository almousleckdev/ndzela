# ADR-0053: Mali's legal entity is corrected from Angata to SKYERS

- **Status:** Accepted
- **Date:** 2026-12-03

## Context

Migrations V24/V25 seeded Mali's tenant data — `countries.legal_name`, `contract_prefix` (`ANG-`),
`contract_template` (`ML-1`), head office, phone, email, branding colour and logo — as **ANGATA SARL**,
a placeholder written before Mali's real signed contract documents (`documents/contract car.docx`,
`documents/Contract moto.pdf`) existed. Mali is now going live as a real tenant, and its real legal entity
is **SKYERS**, operating from Hamdallaye ACI 2000, Bamako. Everywhere Angata's placeholder data was wired
into the Mali theme, PDF, receipts, and arrears e-mails, it must instead read SKYERS: the lessor on every
contract, the brand shown to Mali staff and drivers, and the entity named in the e-mails the arrears job
sends. `countries.contract_template` is also retired by this change (see
[ADR-0054](0054-vehicle-type-and-per-type-contracts.md)): template selection moves from a single
per-country string to the contract's own `template_version`, resolved from the vehicle's type.

## Decision

- Migration **V78** corrects Mali's row in `countries`: `legal_name` → `SKYERS`, `contract_prefix` → `SKY-`
  (so a Mali contract number becomes `SKY-00000001`, …), `head_office` → "Hamdallaye ACI 2000, Rue 229,
  Porte 336, BP E2784, Bamako, Mali", `legal_phone` → `+223 20 22 01 91/99`, `signing_city` → `Bamako`, and
  `legal_form`, `legal_email`, `registry_number` to `NULL` (still to be provided by SKYERS) — and sets
  `contract_template` to `NULL` (no longer a per-country concept — see ADR-0054). `CountryBrand` gains a
  dedicated SKYERS brand (green accent `#15803D`, its own logo asset, Bamako-specific text substitutions)
  resolved by contract template version (`CountryBrand.ofTemplate`), replacing the old Angata-branded
  `CountryBrand.ofCountry("ML")` lookup used by PDFs. The same migration seeds **Wave** into
  `payment_operators` for Mali, inactive (direct integration is a later round of work, not this one).
- The **SKYERS logo asset** (`backend/src/main/resources/contract/skyers-logo.png`) has not been supplied
  as of this change. `CountryBrand.load(...)` already degrades a missing logo file to `null`, and every
  consumer (PDF header, e-mail `logoDataUri()`) already renders that as "no logo" — this is pre-existing,
  defensive behaviour, not new. Mali's documents and e-mails render correctly today, without a logo, until
  the asset is added.
- This is a **correction of seeded data, not new domain concept**: no new table, no new entity. Every
  existing lookup that reads `countries.legal_name`/`.contract_prefix`/branding for Mali picks up SKYERS
  automatically once V78 is applied — no call site needed to change for the entity correction itself.

## Consequences

- **Any environment seeded before this change needs migration V78 run.** There is no manual data fix: the
  migration is the only supported path from Angata's placeholder data to SKYERS's real data, consistent with
  this repository's rule that an applied migration is never edited — V78 is a new file, not a rewrite of
  V24/V25.
- Every Mali contract created, PDF printed, receipt sent, or arrears e-mail dispatched **after** V78 reads
  SKYERS. Contracts created before this change, if any existed under `ML-1`, retain whatever snapshot data
  they were created with (the contract's own `snapshot` JSON is never retroactively rewritten) — none exist
  in production as of this change, since Mali has not yet gone live.
- A real SKYERS logo file is still outstanding; documents render without one until it is supplied and placed
  at the path above. Cosmetic only, not a functional or legal defect.

## Alternatives considered

Editing V24/V25 directly was rejected outright: this repository's own rule forbids changing an applied
migration, and doing so would silently rewrite history for any environment that already ran it rather than
correcting it going forward.

-- V87: contracts:correct_rent lets staff fix a signed contract's daily rent when it was entered
-- wrong at creation (SUPER_ADMIN, ADMIN). The correction is forward-only (ADR-0059): rent_before_correction
-- and rent_corrected_from remember the old rent and the day the fix took effect, so every day already
-- recorded before that day keeps pricing at the old rent; only days from then on use the new one.

INSERT INTO permissions (id, name) VALUES (gen_random_uuid(), 'contracts:correct_rent') ON CONFLICT (name) DO NOTHING;

INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r JOIN permissions p ON r.name IN ('SUPER_ADMIN', 'ADMIN') AND p.name = 'contracts:correct_rent'
ON CONFLICT DO NOTHING;

ALTER TABLE contracts ADD COLUMN rent_before_correction NUMERIC(19,4);
ALTER TABLE contracts ADD COLUMN rent_corrected_from DATE;

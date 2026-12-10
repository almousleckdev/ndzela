-- V82: carrying a used car's billable days to its next driver's contract (super admin, admin only by default).
INSERT INTO permissions (id, name) VALUES (gen_random_uuid(), 'vehicles:carry_over_days') ON CONFLICT (name) DO NOTHING;

INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r JOIN permissions p ON r.name IN ('SUPER_ADMIN', 'ADMIN') AND p.name = 'vehicles:carry_over_days'
ON CONFLICT DO NOTHING;

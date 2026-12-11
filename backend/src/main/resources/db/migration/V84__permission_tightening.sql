-- V84: narrow audit:read/export to SUPER_ADMIN by default; add dashboard:read (every role) and arrears:read
-- (split out of payments:read, granted wherever payments:read already is).

DELETE FROM role_permissions
WHERE permission_id IN (SELECT id FROM permissions WHERE name IN ('audit:read', 'audit:export'))
  AND role_id IN (SELECT id FROM roles WHERE name = 'ADMIN');

INSERT INTO permissions (id, name) VALUES (gen_random_uuid(), 'dashboard:read') ON CONFLICT (name) DO NOTHING;
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r JOIN permissions p ON p.name = 'dashboard:read'
ON CONFLICT DO NOTHING;

INSERT INTO permissions (id, name) VALUES (gen_random_uuid(), 'arrears:read') ON CONFLICT (name) DO NOTHING;
INSERT INTO role_permissions (role_id, permission_id)
SELECT rp.role_id, p.id FROM role_permissions rp
JOIN permissions existing ON existing.id = rp.permission_id AND existing.name = 'payments:read'
JOIN permissions p ON p.name = 'arrears:read'
ON CONFLICT DO NOTHING;

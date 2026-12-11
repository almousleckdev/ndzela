-- V85: last_login_at and must_change_password on users; users:credentials permission (super admin only).

ALTER TABLE users
    ADD COLUMN last_login_at TIMESTAMPTZ,
    ADD COLUMN must_change_password BOOLEAN NOT NULL DEFAULT FALSE;

INSERT INTO permissions (id, name) VALUES (gen_random_uuid(), 'users:credentials') ON CONFLICT (name) DO NOTHING;

INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r JOIN permissions p ON r.name = 'SUPER_ADMIN' AND p.name = 'users:credentials'
ON CONFLICT DO NOTHING;

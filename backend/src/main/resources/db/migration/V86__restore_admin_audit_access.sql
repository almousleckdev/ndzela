-- V86: restores ADMIN's audit:read/audit:export, narrowed to SUPER_ADMIN only by V84 — reverted
-- per business decision (2026-12-11): ADMIN keeps audit access alongside SUPER_ADMIN.

INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r
JOIN permissions p ON p.name IN ('audit:read', 'audit:export')
WHERE r.name = 'ADMIN'
ON CONFLICT DO NOTHING;

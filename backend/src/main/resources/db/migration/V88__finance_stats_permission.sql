-- V88: finance_stats:read gates the "today/yesterday/this week/this month" revenue and
-- energy summary bands on Recharge énergie, Suivi paiements and Gérer impayés, separately
-- from charging:read/payments:read/arrears:read (which keep gating the rest of each page).
-- Seeded wherever any of those three already is (mirrors how arrears:read was split out of
-- payments:read in V84), so no role loses access it already has; a super admin can grant or
-- revoke it per role from /roles going forward.

INSERT INTO permissions (id, name) VALUES (gen_random_uuid(), 'finance_stats:read') ON CONFLICT (name) DO NOTHING;

INSERT INTO role_permissions (role_id, permission_id)
SELECT DISTINCT rp.role_id, p.id FROM role_permissions rp
JOIN permissions existing ON existing.id = rp.permission_id AND existing.name IN ('charging:read', 'payments:read', 'arrears:read')
JOIN permissions p ON p.name = 'finance_stats:read'
ON CONFLICT DO NOTHING;

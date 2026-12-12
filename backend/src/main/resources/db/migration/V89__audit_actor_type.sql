-- V89: tags each audit_logs row as STAFF or DRIVER by who actually did the thing, so the Journal
-- d'audit can split into a Staff tab and a Chauffeurs tab. Every existing row predates driver-originated
-- recording (driver mobile-app logins, logouts, and payment attempts), so it defaults to STAFF.

ALTER TABLE audit_logs ADD COLUMN actor_type VARCHAR(10) NOT NULL DEFAULT 'STAFF';

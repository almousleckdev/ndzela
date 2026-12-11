-- V83: capture the staff member's name at audit write time, alongside the sign-in email.
ALTER TABLE audit_logs ADD COLUMN actor_name VARCHAR(255);

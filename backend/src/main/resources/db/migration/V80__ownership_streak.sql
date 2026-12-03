ALTER TABLE contracts ADD COLUMN ownership_streak_started_at DATE;
UPDATE contracts SET ownership_streak_started_at = start_date;

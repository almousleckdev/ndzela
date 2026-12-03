-- A Mali car/moto contract is tacitly renewed day to day: it has no fixed end, day count or total price.
ALTER TABLE contracts ALTER COLUMN end_date DROP NOT NULL;
ALTER TABLE contracts ALTER COLUMN billable_days DROP NOT NULL;
ALTER TABLE contracts ALTER COLUMN total_price DROP NOT NULL;

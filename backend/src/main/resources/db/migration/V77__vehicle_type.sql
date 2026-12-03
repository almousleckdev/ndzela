-- V77__vehicle_type.sql: a vehicle is a car or a moto (Mali has both; Gabon has only cars today).
ALTER TABLE vehicles ADD COLUMN vehicle_type VARCHAR(10) NOT NULL DEFAULT 'CAR';

-- Kör en gång mot en befintlig restaurant_db innan den nya backendversionen deployas.
USE restaurant_db;

ALTER TABLE employees
    ADD COLUMN active BOOLEAN NOT NULL DEFAULT TRUE AFTER role;

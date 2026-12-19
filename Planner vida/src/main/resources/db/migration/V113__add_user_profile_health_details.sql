ALTER TABLE planner_users
    ADD COLUMN birth_date DATE,
    ADD COLUMN diagnoses VARCHAR(2000) NOT NULL DEFAULT '';

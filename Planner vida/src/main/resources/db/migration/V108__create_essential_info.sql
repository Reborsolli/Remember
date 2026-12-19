CREATE TABLE essential_info (
    user_id BIGINT PRIMARY KEY REFERENCES planner_users(id) ON DELETE CASCADE,
    important_contacts TEXT NOT NULL DEFAULT '',
    allergies TEXT NOT NULL DEFAULT '',
    blood_type VARCHAR(20) NOT NULL DEFAULT '',
    continuous_medications TEXT NOT NULL DEFAULT '',
    important_locations TEXT NOT NULL DEFAULT '',
    emergency_instructions TEXT NOT NULL DEFAULT '',
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE where_stopped_state (
    user_id BIGINT PRIMARY KEY REFERENCES planner_users(id) ON DELETE CASCADE,
    note_text VARCHAR(280) NOT NULL CHECK (length(trim(note_text)) BETWEEN 1 AND 280),
    recorded_at TIMESTAMPTZ NOT NULL
);

CREATE TABLE daily_energy_entries (
    user_id BIGINT NOT NULL REFERENCES planner_users(id) ON DELETE CASCADE,
    entry_date DATE NOT NULL,
    energy_level VARCHAR(16) NOT NULL CHECK (energy_level IN ('low', 'medium', 'high')),
    recorded_at TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (user_id, entry_date)
);

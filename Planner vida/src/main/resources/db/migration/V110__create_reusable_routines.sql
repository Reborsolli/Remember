CREATE TABLE reusable_routines (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES planner_users(id) ON DELETE CASCADE,
    title VARCHAR(80) NOT NULL CHECK (length(trim(title)) BETWEEN 1 AND 80),
    sort_order INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_reusable_routines_user_order
    ON reusable_routines(user_id, sort_order, id);

CREATE TABLE routine_steps (
    id BIGSERIAL PRIMARY KEY,
    routine_id BIGINT NOT NULL REFERENCES reusable_routines(id) ON DELETE CASCADE,
    title VARCHAR(120) NOT NULL CHECK (length(trim(title)) BETWEEN 1 AND 120),
    step_order INTEGER NOT NULL,
    UNIQUE (routine_id, step_order)
);

CREATE TABLE routine_step_completions (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES planner_users(id) ON DELETE CASCADE,
    step_id BIGINT NOT NULL REFERENCES routine_steps(id) ON DELETE CASCADE,
    completion_date DATE NOT NULL,
    completed_at TIMESTAMPTZ NOT NULL,
    UNIQUE (user_id, step_id, completion_date)
);

CREATE INDEX idx_routine_completions_user_date
    ON routine_step_completions(user_id, completion_date);

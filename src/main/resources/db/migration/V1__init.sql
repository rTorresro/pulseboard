-- Pulseboard initial schema
-- Matches the JPA entities exactly so Hibernate's `ddl-auto=validate` accepts it.

CREATE TABLE users (
    id          BIGSERIAL PRIMARY KEY,
    email       VARCHAR(255) NOT NULL UNIQUE,
    password    VARCHAR(255) NOT NULL,
    name        VARCHAR(255) NOT NULL,
    created_at  TIMESTAMP(6) WITH TIME ZONE NOT NULL
);

CREATE TABLE tasks (
    id              BIGSERIAL PRIMARY KEY,
    user_id         BIGINT NOT NULL REFERENCES users(id),
    title           VARCHAR(255) NOT NULL,
    description     TEXT,
    context_type    VARCHAR(255) NOT NULL,
    status          VARCHAR(255) NOT NULL,
    scheduled_start TIMESTAMP(6) WITH TIME ZONE,
    scheduled_end   TIMESTAMP(6) WITH TIME ZONE,
    actual_start    TIMESTAMP(6) WITH TIME ZONE,
    actual_end      TIMESTAMP(6) WITH TIME ZONE,
    energy_rating   INTEGER,
    created_at      TIMESTAMP(6) WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_tasks_user_scheduled_start ON tasks (user_id, scheduled_start);
CREATE INDEX idx_tasks_user_status          ON tasks (user_id, status);
CREATE INDEX idx_tasks_user_actual_end      ON tasks (user_id, actual_end);

CREATE TABLE streaks (
    id                  BIGSERIAL PRIMARY KEY,
    user_id             BIGINT NOT NULL UNIQUE REFERENCES users(id),
    current_streak      INTEGER NOT NULL,
    longest_streak      INTEGER NOT NULL,
    last_completed_date DATE
);

CREATE TABLE daily_logs (
    id              BIGSERIAL PRIMARY KEY,
    user_id         BIGINT NOT NULL REFERENCES users(id),
    date            DATE NOT NULL,
    pulse_score     DOUBLE PRECISION NOT NULL,
    completion_rate DOUBLE PRECISION NOT NULL,
    planned_count   INTEGER NOT NULL,
    completed_count INTEGER NOT NULL,
    abandoned_count INTEGER NOT NULL,
    CONSTRAINT uk_daily_logs_user_date UNIQUE (user_id, date)
);

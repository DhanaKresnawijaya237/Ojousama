-- Ojousama initial PostgreSQL schema (spec §6.2)

-- 1. User profiles, bedtime schedules, and cached streak counters
CREATE TABLE IF NOT EXISTS users (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    firebase_uid TEXT UNIQUE NOT NULL,
    username TEXT UNIQUE NOT NULL,
    username_confirmed BOOLEAN NOT NULL DEFAULT FALSE,
    fcm_token TEXT,
    timezone TEXT NOT NULL DEFAULT 'UTC',
    bedtime_start TIME NOT NULL DEFAULT '23:30:00',
    bedtime_end TIME NOT NULL DEFAULT '07:00:00',
    grace_minutes INT NOT NULL DEFAULT 5 CHECK (grace_minutes >= 0),
    current_streak INT NOT NULL DEFAULT 0,
    longest_streak INT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_users_username_lower ON users (LOWER(username));

-- 2. Mutual friendships (enforces single canonical row per pair)
CREATE TABLE IF NOT EXISTS friendships (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    requester_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    addressee_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    status TEXT NOT NULL CHECK (status IN ('pending', 'accepted', 'blocked')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CHECK (requester_id <> addressee_id)
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_friendships_unique_pair
    ON friendships (LEAST(requester_id, addressee_id), GREATEST(requester_id, addressee_id));

CREATE INDEX IF NOT EXISTS idx_friendships_lookup_requester ON friendships (requester_id, status);
CREATE INDEX IF NOT EXISTS idx_friendships_lookup_addressee ON friendships (addressee_id, status);

-- 3. Range-partitioned app usage log (retains 90 days of bedtime-relevant sessions)
CREATE TABLE IF NOT EXISTS usage_sessions (
    id BIGINT GENERATED ALWAYS AS IDENTITY,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    night_date DATE NOT NULL,
    client_session_id UUID NOT NULL,
    source TEXT NOT NULL DEFAULT 'live' CHECK (source IN ('live', 'backfill')),
    app_package TEXT NOT NULL,
    app_label TEXT NOT NULL,
    started_at TIMESTAMPTZ NOT NULL,
    ended_at TIMESTAMPTZ NOT NULL,
    duration_sec INT NOT NULL CHECK (duration_sec >= 0),
    during_bedtime BOOLEAN NOT NULL DEFAULT FALSE,
    CHECK (ended_at >= started_at),
    PRIMARY KEY (user_id, night_date, id),
    UNIQUE (user_id, night_date, client_session_id)
) PARTITION BY RANGE (night_date);

CREATE TABLE IF NOT EXISTS usage_sessions_2026_12 PARTITION OF usage_sessions
    FOR VALUES FROM ('2026-12-01') TO ('2027-01-01');

CREATE TABLE IF NOT EXISTS usage_sessions_2027_01 PARTITION OF usage_sessions
    FOR VALUES FROM ('2027-01-01') TO ('2027-02-01');

CREATE TABLE IF NOT EXISTS usage_sessions_2027_02 PARTITION OF usage_sessions
    FOR VALUES FROM ('2027-02-01') TO ('2027-03-01');

CREATE TABLE IF NOT EXISTS usage_sessions_2027_03 PARTITION OF usage_sessions
    FOR VALUES FROM ('2027-03-01') TO ('2027-04-01');

CREATE TABLE IF NOT EXISTS usage_sessions_default PARTITION OF usage_sessions DEFAULT;

CREATE INDEX IF NOT EXISTS idx_usage_sessions_bedtime_apps
    ON usage_sessions (user_id, night_date, app_label)
    WHERE during_bedtime = TRUE;

-- 4. Pre-aggregated nightly rollup (lifetime retention for streaks & charts)
CREATE TABLE IF NOT EXISTS nightly_summaries (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    night_date DATE NOT NULL,
    bedtime_target_start TIMESTAMPTZ NOT NULL,
    bedtime_target_end TIMESTAMPTZ NOT NULL,
    total_bedtime_usage_sec INT NOT NULL DEFAULT 0,
    unlock_count INT NOT NULL DEFAULT 0,
    last_active_at TIMESTAMPTZ,
    top_app_label TEXT,
    outcome TEXT NOT NULL CHECK (outcome IN ('passed', 'failed', 'unverified')),
    streak_after_night INT NOT NULL DEFAULT 0,
    UNIQUE (user_id, night_date)
);

CREATE INDEX IF NOT EXISTS idx_nightly_summaries_user_date_desc
    ON nightly_summaries (user_id, night_date DESC);

-- 5. Social accountability nudges
CREATE TABLE IF NOT EXISTS nudges (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    sender_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    receiver_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    night_date DATE NOT NULL,
    app_context TEXT,
    message TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_nudges_receiver_night
    ON nudges (receiver_id, night_date DESC);

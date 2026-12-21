--liquibase formatted sql
--changeset admin:008
ALTER TABLE mc.quests ADD COLUMN is_daily boolean NOT NULL DEFAULT true,
                      ADD COLUMN archived boolean NOT NULL DEFAULT false;
ALTER TABLE mc.players ADD COLUMN excluded_from_leaderboard boolean NOT NULL DEFAULT false;

CREATE TABLE mc.sanctions (
    player_id bigint PRIMARY KEY REFERENCES mc.players ON DELETE CASCADE,
    type text NOT NULL CHECK (type IN ('DAY','WEEK','MONTH','PERMANENT','SHADOW')),
    reason text NOT NULL,
    comment text,
    created_at timestamptz NOT NULL DEFAULT now(),
    expires_at timestamptz
);

CREATE VIEW mc.active_sanctions AS SELECT * FROM mc.sanctions
    WHERE expires_at IS NULL OR expires_at > now();

CREATE TABLE mc.admin_audit (
    id bigserial PRIMARY KEY,
    created_at timestamptz NOT NULL DEFAULT now(),
    actor text NOT NULL,
    details text NOT NULL,
    type text NOT NULL
);

CREATE TABLE mc.anticheat_config (
    singleton boolean PRIMARY KEY DEFAULT true CHECK (singleton),
    daily_cap int NOT NULL,
    min_interval_ms int,
    risk_threshold int NOT NULL
);
INSERT INTO mc.anticheat_config (daily_cap, risk_threshold) VALUES (300, 70);

CREATE TABLE mc.anticheat_logs (
    id bigserial PRIMARY KEY,
    checked_at timestamptz NOT NULL DEFAULT now(),
    player_id bigint NOT NULL REFERENCES mc.players ON DELETE CASCADE,
    branch_id bigint NOT NULL REFERENCES mc.development_branches,
    quest_title text NOT NULL,
    completion_id bigint UNIQUE REFERENCES mc.quest_completions ON DELETE CASCADE,
    xp_awarded int NOT NULL,
    risk_score int NOT NULL,
    reason text NOT NULL,
    verdict text NOT NULL DEFAULT 'SUSPICIOUS'
);
CREATE INDEX completion_activity ON mc.quest_completions (completion_date, player_id);

-- Snapshot the actual rewards, as the quest may be edited before moderation.
CREATE TABLE mc.incident_rewards (
    completion_id bigint NOT NULL REFERENCES mc.anticheat_logs(completion_id) ON DELETE CASCADE,
    stat_code text NOT NULL,
    points int NOT NULL,
    xp int NOT NULL,
    PRIMARY KEY (completion_id, stat_code)
);

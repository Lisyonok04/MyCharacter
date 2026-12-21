--liquibase formatted sql
--changeset queue:008-commands
CREATE TABLE mc.commands (
    id uuid PRIMARY KEY,
    issuer text NOT NULL,
    subject text NOT NULL,
    request_key uuid NOT NULL,
    payload text NOT NULL,
    created_at timestamptz NOT NULL DEFAULT clock_timestamp(),
    published_at timestamptz,
    finished_at timestamptz,
    status integer,
    result text,
    UNIQUE (issuer, subject, request_key)
);
CREATE UNIQUE INDEX one_pending_command ON mc.commands (issuer, subject) WHERE status IS NULL;
CREATE INDEX pending_commands ON mc.commands (created_at) WHERE status IS NULL;
CREATE INDEX completed_commands ON mc.commands (finished_at) WHERE status IS NOT NULL;

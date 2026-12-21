--liquibase formatted sql
--changeset progress:007-branch-selection
ALTER TABLE mc.player_branches ADD COLUMN selected BOOLEAN NOT NULL DEFAULT TRUE;

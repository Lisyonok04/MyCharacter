--liquibase formatted sql
--changeset auth:009-remove-legacy-password-hash
ALTER TABLE mc.players DROP COLUMN password_hash;

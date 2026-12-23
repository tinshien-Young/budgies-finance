-- Prevent concurrent balance changes from silently overwriting each other.
ALTER TABLE accounts
    ADD COLUMN version BIGINT NOT NULL DEFAULT 0;

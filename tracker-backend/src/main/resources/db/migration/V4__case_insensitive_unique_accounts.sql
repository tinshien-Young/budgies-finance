-- =========================================================
-- Migration: 004_case_insensitive_unique_accounts
-- Prevents duplicate account names for the same user.
-- =========================================================

BEGIN;

CREATE UNIQUE INDEX idx_accounts_user_lower_name_unique
    ON accounts (user_id, lower(name));

COMMIT;

-- =========================================================
-- Migration: 003_case_insensitive_email_unique_categories
-- Enforces case-insensitive user emails and prevents duplicate
-- category names for the same user.
-- =========================================================

BEGIN;

-- Users cannot register or update to emails that differ only by case.
CREATE UNIQUE INDEX idx_users_email_lower_unique
    ON users (lower(email));

-- User-owned categories must have unique names per user, ignoring case.
-- Global default categories have user_id = NULL and are intentionally excluded.
CREATE UNIQUE INDEX idx_categories_user_lower_name_unique
    ON categories (user_id, lower(name))
    WHERE user_id IS NOT NULL;

COMMIT;

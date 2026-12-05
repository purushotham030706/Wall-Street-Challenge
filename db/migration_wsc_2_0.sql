-- =====================================================================
-- Wall Street Challenge 2.0  |  db/migration_wsc_2_0.sql
-- Idempotent forward migration preserving all 42 existing tables.
-- Run as privileged DBA (root) on wsc (and wsc_test if desired).
-- =====================================================================

USE wsc;

-- Add preferred_market column to user_preference if not already present
SET @col_exists := (
    SELECT COUNT(*)
    FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'user_preference'
      AND COLUMN_NAME = 'preferred_market'
);

SET @ddl := IF(
    @col_exists = 0,
    'ALTER TABLE user_preference ADD COLUMN preferred_market VARCHAR(10) NOT NULL DEFAULT ''INDIA'' AFTER timezone',
    'SELECT ''user_preference.preferred_market already exists'' AS info'
);

PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

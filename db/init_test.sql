-- =====================================================================
-- Wall Street Challenge  |  db/init_test.sql  |  MySQL 8.0.19+
-- Initializes the isolated test database (wsc_test) from repository root:
--   mysql -u root -p < db/init_test.sql
-- =====================================================================
CREATE DATABASE IF NOT EXISTS wsc_test
  CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE wsc_test;
SOURCE schema.sql;
SOURCE seed.sql;

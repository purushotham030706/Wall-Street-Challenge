-- =====================================================================
-- Wall Street Challenge  |  db/init_dev.sql  |  MySQL 8.0.19+
-- Initializes the local development database (wsc) from repository root:
--   mysql -u root -p < db/init_dev.sql
-- =====================================================================
CREATE DATABASE IF NOT EXISTS wsc
  CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE wsc;
SOURCE schema.sql;
SOURCE seed.sql;

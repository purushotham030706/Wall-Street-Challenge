-- =====================================================================
-- Wall Street Challenge  |  db/privileges_test.sql  |  MySQL 8.0.19+
-- Least-privilege grants for the isolated integration-test account:
--   'wsc_test_user'@'localhost'
--
-- Target scope: wsc_test ONLY (zero access to wsc or MySQL system schemas).
-- Prerequisites:
--   1. wsc_test has been initialized via db/init_test.sql.
--   2. 'wsc_test_user'@'localhost' has already been created interactively
--      with a locally supplied strong password.
--
-- Safety: Contains NO passwords, NO CREATE/DROP/ALTER USER, NO REVOKE,
--         NO DELETE, NO DDL, and NO GRANT OPTION or global privileges.
-- =====================================================================

-- 1. Read-only reference tables required by DatabaseValidationIT & AdminBootstrap
GRANT SELECT ON wsc_test.role        TO 'wsc_test_user'@'localhost';
GRANT SELECT ON wsc_test.instrument  TO 'wsc_test_user'@'localhost';
GRANT SELECT ON wsc_test.exchange    TO 'wsc_test_user'@'localhost';
GRANT SELECT ON wsc_test.data_source TO 'wsc_test_user'@'localhost';

-- 2. Append-only financial, audit, and simulated-bar tables (SELECT, INSERT only)
-- Preserves append-only invariants in wsc_test: no UPDATE or DELETE permitted.
GRANT SELECT, INSERT ON wsc_test.wallet_ledger  TO 'wsc_test_user'@'localhost';
GRANT SELECT, INSERT ON wsc_test.trade          TO 'wsc_test_user'@'localhost';
GRANT SELECT, INSERT ON wsc_test.audit_log      TO 'wsc_test_user'@'localhost';
GRANT SELECT, INSERT ON wsc_test.price_path_bar TO 'wsc_test_user'@'localhost';

-- 3. Mutable operational tables exercised by DatabaseValidationIT, AdminBootstrap,
--    CareerOwnershipService, and TradeExecutionService (SELECT, INSERT, UPDATE only)
-- Covers FOR UPDATE locking reads and ON DUPLICATE KEY UPDATE on holding without DELETE/DDL.
GRANT SELECT, INSERT, UPDATE ON wsc_test.app_user         TO 'wsc_test_user'@'localhost';
GRANT SELECT, INSERT, UPDATE ON wsc_test.investor_profile TO 'wsc_test_user'@'localhost';
GRANT SELECT, INSERT, UPDATE ON wsc_test.user_preference  TO 'wsc_test_user'@'localhost';
GRANT SELECT, INSERT, UPDATE ON wsc_test.price_path       TO 'wsc_test_user'@'localhost';
GRANT SELECT, INSERT, UPDATE ON wsc_test.simulation       TO 'wsc_test_user'@'localhost';
GRANT SELECT, INSERT, UPDATE ON wsc_test.trading_account  TO 'wsc_test_user'@'localhost';
GRANT SELECT, INSERT, UPDATE ON wsc_test.career           TO 'wsc_test_user'@'localhost';
GRANT SELECT, INSERT, UPDATE ON wsc_test.wallet           TO 'wsc_test_user'@'localhost';
GRANT SELECT, INSERT, UPDATE ON wsc_test.trade_order      TO 'wsc_test_user'@'localhost';
GRANT SELECT, INSERT, UPDATE ON wsc_test.holding          TO 'wsc_test_user'@'localhost';

-- 4. Verify resulting grants
SHOW GRANTS FOR 'wsc_test_user'@'localhost';

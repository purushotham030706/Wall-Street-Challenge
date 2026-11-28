-- =====================================================================
-- Wall Street Challenge  |  db/privileges.sql  |  MySQL 8.0.19+
-- Least-privilege runtime database user setup.
-- Run as a privileged DBA account AFTER schema.sql and seed.sql.
-- Before running, replace 'CHANGE_ME_STRONG_APP_PASSWORD' with a strong
-- password from your secret manager / environment (never commit real passwords).
-- =====================================================================

CREATE USER IF NOT EXISTS 'wsc_app'@'localhost'
  IDENTIFIED BY 'CHANGE_ME_STRONG_APP_PASSWORD';

-- Ensure no accidental global/DDL privileges exist on the runtime account
REVOKE ALL PRIVILEGES, GRANT OPTION FROM 'wsc_app'@'localhost';

-- 1. Read-only reference tables (runtime reads only; admin/migrations manage these)
GRANT SELECT ON wsc.role            TO 'wsc_app'@'localhost';
GRANT SELECT ON wsc.currency        TO 'wsc_app'@'localhost';
GRANT SELECT ON wsc.exchange        TO 'wsc_app'@'localhost';
GRANT SELECT ON wsc.data_source     TO 'wsc_app'@'localhost';
GRANT SELECT ON wsc.instrument_type TO 'wsc_app'@'localhost';
GRANT SELECT ON wsc.sector          TO 'wsc_app'@'localhost';
GRANT SELECT ON wsc.instrument      TO 'wsc_app'@'localhost';
GRANT SELECT ON wsc.benchmark       TO 'wsc_app'@'localhost';
GRANT SELECT ON wsc.investor_level  TO 'wsc_app'@'localhost';
GRANT SELECT ON wsc.ai_persona      TO 'wsc_app'@'localhost';
GRANT SELECT ON wsc.achievement     TO 'wsc_app'@'localhost';
GRANT SELECT ON wsc.fx_rate         TO 'wsc_app'@'localhost';

-- 2. Mutable operational tables (SELECT, INSERT, UPDATE only — NO DELETE, NO DDL)
GRANT SELECT, INSERT, UPDATE ON wsc.app_user             TO 'wsc_app'@'localhost';
GRANT SELECT, INSERT, UPDATE ON wsc.password_reset_token TO 'wsc_app'@'localhost';
GRANT SELECT, INSERT         ON wsc.login_attempt        TO 'wsc_app'@'localhost';
GRANT SELECT, INSERT, UPDATE ON wsc.user_preference      TO 'wsc_app'@'localhost';
GRANT SELECT, INSERT, UPDATE ON wsc.investor_profile     TO 'wsc_app'@'localhost';
GRANT SELECT, INSERT, UPDATE ON wsc.import_batch         TO 'wsc_app'@'localhost';
GRANT SELECT, INSERT         ON wsc.price_history        TO 'wsc_app'@'localhost';
GRANT SELECT, INSERT, UPDATE ON wsc.price_path           TO 'wsc_app'@'localhost';
GRANT SELECT, INSERT         ON wsc.price_path_bar       TO 'wsc_app'@'localhost';
GRANT SELECT, INSERT         ON wsc.market_event         TO 'wsc_app'@'localhost';
GRANT SELECT, INSERT, UPDATE ON wsc.simulation           TO 'wsc_app'@'localhost';
GRANT SELECT, INSERT, UPDATE ON wsc.market_session       TO 'wsc_app'@'localhost';
GRANT SELECT, INSERT, UPDATE ON wsc.market_snapshot      TO 'wsc_app'@'localhost';
GRANT SELECT, INSERT, UPDATE ON wsc.trading_account      TO 'wsc_app'@'localhost';
GRANT SELECT, INSERT, UPDATE ON wsc.career               TO 'wsc_app'@'localhost';
GRANT SELECT, INSERT, UPDATE ON wsc.wallet               TO 'wsc_app'@'localhost';
GRANT SELECT, INSERT         ON wsc.fx_conversion        TO 'wsc_app'@'localhost';
GRANT SELECT, INSERT, UPDATE ON wsc.trade_order          TO 'wsc_app'@'localhost';
GRANT SELECT, INSERT, UPDATE ON wsc.holding              TO 'wsc_app'@'localhost';
GRANT SELECT, INSERT, UPDATE ON wsc.season               TO 'wsc_app'@'localhost';
GRANT SELECT, INSERT, UPDATE ON wsc.season_participation TO 'wsc_app'@'localhost';
GRANT SELECT, INSERT         ON wsc.career_achievement   TO 'wsc_app'@'localhost';
GRANT SELECT, INSERT, UPDATE ON wsc.system_setting       TO 'wsc_app'@'localhost';

-- 3. Strictly append-only financial, progression, and audit tables (SELECT, INSERT ONLY)
-- Prevents casual UPDATE or DELETE of historical ledger, trade, snapshot, or ranking records.
GRANT SELECT, INSERT ON wsc.wallet_ledger      TO 'wsc_app'@'localhost';
GRANT SELECT, INSERT ON wsc.trade              TO 'wsc_app'@'localhost';
GRANT SELECT, INSERT ON wsc.portfolio_snapshot TO 'wsc_app'@'localhost';
GRANT SELECT, INSERT ON wsc.ai_decision_log    TO 'wsc_app'@'localhost';
GRANT SELECT, INSERT ON wsc.season_result      TO 'wsc_app'@'localhost';
GRANT SELECT, INSERT ON wsc.xp_event           TO 'wsc_app'@'localhost';
GRANT SELECT, INSERT ON wsc.audit_log          TO 'wsc_app'@'localhost';

FLUSH PRIVILEGES;

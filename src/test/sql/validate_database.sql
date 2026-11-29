-- =====================================================================
-- Wall Street Challenge  |  src/test/sql/validate_database.sql
-- Target: MySQL 8.0.19+
-- Run ONLY against an isolated test database (e.g. wsc_test) AFTER schema.sql and seed.sql:
--   mysql -u root -p < db/init_test.sql
--   mysql -u root -p wsc_test < src/test/sql/validate_database.sql
-- Safety guard refuses execution against the development database 'wsc'.
-- =====================================================================
SET NAMES utf8mb4;

-- ---------------------------------------------------------------------
-- 10. Seeded instrument counts, exchange mappings, and data provenance
-- ---------------------------------------------------------------------
DELIMITER $$

DROP PROCEDURE IF EXISTS sp_wsc_assert$$
CREATE PROCEDURE sp_wsc_assert(IN cond TINYINT(1), IN msg VARCHAR(255))
BEGIN
  IF cond IS NULL OR cond <> 1 THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = msg;
  END IF;
END$$

DROP PROCEDURE IF EXISTS sp_wsc_validate_all$$
CREATE PROCEDURE sp_wsc_validate_all()
BEGIN
  DECLARE v_count INT DEFAULT 0;
  DECLARE v_sensex_exch VARCHAR(10);
  DECLARE v_nifty_exch VARCHAR(10);
  DECLARE v_failed TINYINT(1) DEFAULT 0;

  -- Safety guard: refuse running destructive test fixtures against development DB 'wsc'
  CALL sp_wsc_assert(
    DATABASE() IS NOT NULL AND LOWER(DATABASE()) <> 'wsc',
    CONCAT('Refusing to run validate_database.sql against development database: ', IFNULL(DATABASE(), 'NULL'))
  );

  -- Check 1: Seeded counts & exchange mappings
  SELECT COUNT(*) INTO v_count FROM instrument WHERE is_tradable = 1;
  CALL sp_wsc_assert(v_count = 50, CONCAT('Expected 50 tradable instruments, got ', v_count));

  SELECT COUNT(*) INTO v_count
  FROM instrument i JOIN instrument_type it ON it.id = i.instrument_type_id
  WHERE it.code = 'EQUITY' AND i.is_tradable = 1;
  CALL sp_wsc_assert(v_count = 40, CONCAT('Expected 40 EQUITY instruments, got ', v_count));

  SELECT COUNT(*) INTO v_count
  FROM instrument i JOIN instrument_type it ON it.id = i.instrument_type_id
  WHERE it.code = 'ETF' AND i.is_tradable = 1;
  CALL sp_wsc_assert(v_count = 10, CONCAT('Expected 10 ETF instruments, got ', v_count));

  SELECT COUNT(*) INTO v_count
  FROM instrument i JOIN instrument_type it ON it.id = i.instrument_type_id
  WHERE it.code = 'INDEX' AND i.is_tradable = 0;
  CALL sp_wsc_assert(v_count = 2, CONCAT('Expected 2 non-tradable INDEX instruments, got ', v_count));

  SELECT ex.code INTO v_sensex_exch
  FROM instrument i JOIN exchange ex ON ex.id = i.exchange_id
  WHERE i.symbol = 'SENSEX';
  CALL sp_wsc_assert(v_sensex_exch = 'BSE', CONCAT('SENSEX must belong to BSE, got ', v_sensex_exch));

  SELECT ex.code INTO v_nifty_exch
  FROM instrument i JOIN exchange ex ON ex.id = i.exchange_id
  WHERE i.symbol = 'NIFTY50';
  CALL sp_wsc_assert(v_nifty_exch = 'NSE', CONCAT('NIFTY50 must belong to NSE, got ', v_nifty_exch));

  SELECT COUNT(*) INTO v_count
  FROM instrument i JOIN data_source ds ON ds.id = i.data_source_id
  WHERE ds.code <> 'MANUAL';
  CALL sp_wsc_assert(v_count = 0, 'All seeded instruments must use MANUAL data_source');

  SELECT COUNT(*) INTO v_count FROM app_user;
  CALL sp_wsc_assert(v_count = 0, 'seed.sql must NOT insert any app_user or plaintext password');

  -- Check 1b: Currency & historical-data settings
  SELECT COUNT(*) INTO v_count FROM currency WHERE code = 'INR' AND is_active = 1;
  CALL sp_wsc_assert(v_count = 1, 'INR must be active');
  SELECT COUNT(*) INTO v_count FROM currency WHERE code IN ('USD','EUR','GBP') AND is_active = 0;
  CALL sp_wsc_assert(v_count = 3, 'Foreign placeholder currencies (USD, EUR, GBP) must be inactive in MVP');

  SELECT setting_value INTO @min_hist_bars FROM system_setting WHERE setting_key = 'min_historical_bars';
  CALL sp_wsc_assert(@min_hist_bars = '260', CONCAT('Expected min_historical_bars=260, got ', IFNULL(@min_hist_bars, 'NULL')));

  -- Check 2: Foreign keys exist across key relationships (uses current DATABASE() for isolated wsc_verification)
  SELECT COUNT(*) INTO v_count
  FROM information_schema.TABLE_CONSTRAINTS
  WHERE CONSTRAINT_SCHEMA = DATABASE() AND CONSTRAINT_TYPE = 'FOREIGN KEY';
  CALL sp_wsc_assert(v_count >= 40, CONCAT('Expected >= 40 foreign key constraints, got ', v_count));

  -- Setup baseline test fixtures
  INSERT INTO app_user (username, email, password_hash, role_id) VALUES
    ('test_u1', 'u1@example.com', '$2a$12$C6UzMDM.H6dfI/f/IKxGhu5r5s2gG5dH9m2V0vE6R3g6w1o1uQm7K', 1),
    ('test_u2', 'u2@example.com', '$2a$12$C6UzMDM.H6dfI/f/IKxGhu5r5s2gG5dH9m2V0vE6R3g6w1o1uQm7K', 1);
  SET @u1 = (SELECT id FROM app_user WHERE username = 'test_u1');
  SET @u2 = (SELECT id FROM app_user WHERE username = 'test_u2');

  INSERT INTO price_path (kind, seed, base_date) VALUES ('WORLD', 42, '2026-01-01');
  SET @pp = LAST_INSERT_ID();

  INSERT INTO simulation (kind, user_id, price_path_id, sim_date) VALUES
    ('CAREER', @u1, @pp, '2026-01-01'),
    ('CAREER', @u2, @pp, '2026-01-01');
  SET @sim1 = (SELECT id FROM simulation WHERE user_id = @u1 AND kind = 'CAREER');
  SET @sim2 = (SELECT id FROM simulation WHERE user_id = @u2 AND kind = 'CAREER');

  INSERT INTO trading_account (account_type, user_id, simulation_id, base_currency) VALUES
    ('CAREER', @u1, @sim1, 'INR'),
    ('CAREER', @u2, @sim2, 'INR');
  SET @acct1 = (SELECT id FROM trading_account WHERE simulation_id = @sim1 AND user_id = @u1);
  SET @acct2 = (SELECT id FROM trading_account WHERE simulation_id = @sim2 AND user_id = @u2);

  -- Check 5a: Invalid ownership - trading_account with user_id u1 pointing to sim2 (owned by u2)
  BEGIN
    DECLARE CONTINUE HANDLER FOR SQLEXCEPTION SET v_failed = 1;
    SET v_failed = 0;
    INSERT INTO trading_account (account_type, user_id, simulation_id, base_currency)
      VALUES ('PRACTICE', @u1, @sim2, 'INR');
  END;
  CALL sp_wsc_assert(v_failed = 1, 'Expected FK failure when trading_account owner != simulation owner');

  -- Check 5b: Invalid ownership - career for u1 referencing sim2 (owned by u2)
  BEGIN
    DECLARE CONTINUE HANDLER FOR SQLEXCEPTION SET v_failed = 1;
    SET v_failed = 0;
    INSERT INTO career (user_id, simulation_id, trading_account_id, account_type, starting_balance)
      VALUES (@u1, @sim2, @acct1, 'CAREER', 1000000.0000);
  END;
  CALL sp_wsc_assert(v_failed = 1, 'Expected FK failure when career owner != simulation owner');

  -- Check 5c: Invalid ownership - career for u1 referencing acct2 (owned by u2)
  BEGIN
    DECLARE CONTINUE HANDLER FOR SQLEXCEPTION SET v_failed = 1;
    SET v_failed = 0;
    INSERT INTO career (user_id, simulation_id, trading_account_id, account_type, starting_balance)
      VALUES (@u1, @sim1, @acct2, 'CAREER', 1000000.0000);
  END;
  CALL sp_wsc_assert(v_failed = 1, 'Expected FK failure when career owner != trading_account owner');

  -- Valid career insert
  INSERT INTO career (user_id, simulation_id, trading_account_id, account_type, starting_balance)
    VALUES (@u1, @sim1, @acct1, 'CAREER', 1000000.0000);

  -- Check 6: Duplicate historical price record rejected
  SET @inst = (SELECT id FROM instrument WHERE symbol = 'RELIANCE' LIMIT 1);
  SET @csv_src = (SELECT id FROM data_source WHERE code = 'CSV_IMPORT');
  INSERT INTO price_history (instrument_id, price_date, open_price, high_price, low_price, close_price, volume, data_source_id)
    VALUES (@inst, '2025-12-31', 100.00, 105.00, 99.00, 102.00, 1000, @csv_src);
  BEGIN
    DECLARE CONTINUE HANDLER FOR SQLEXCEPTION SET v_failed = 1;
    SET v_failed = 0;
    INSERT INTO price_history (instrument_id, price_date, open_price, high_price, low_price, close_price, volume, data_source_id)
      VALUES (@inst, '2025-12-31', 101.00, 106.00, 100.00, 103.00, 1200, @csv_src);
  END;
  CALL sp_wsc_assert(v_failed = 1, 'Expected unique constraint failure on duplicate (instrument_id, price_date)');

  -- Check 7 & 8: Wallet ledger accounting & fee calculation consistency
  INSERT INTO wallet (trading_account_id, currency_code, available_balance) VALUES (@acct1, 'INR', 100000.0000);
  SET @w1 = LAST_INSERT_ID();
  INSERT INTO wallet_ledger (wallet_id, entry_type, amount, balance_after, sim_date, memo)
    VALUES (@w1, 'INITIAL_FUNDING', 100000.0000, 100000.0000, '2026-01-01', 'Seed test funding');

  INSERT INTO trade_order (trading_account_id, instrument_id, side, order_type, quantity, status, filled_quantity, avg_fill_price, fee_total, client_request_id, sim_date)
    VALUES (@acct1, @inst, 'BUY', 'MARKET', 10.000000, 'FILLED', 10.000000, 1000.0000, 5.0000, '11111111-1111-1111-1111-111111111111', '2026-01-01');
  SET @ord1 = LAST_INSERT_ID();

  -- Wrong net_cash_effect (ignoring fee) must be rejected by ck_trade_net_cash
  BEGIN
    DECLARE CONTINUE HANDLER FOR SQLEXCEPTION SET v_failed = 1;
    SET v_failed = 0;
    INSERT INTO trade (order_id, fill_seq, trading_account_id, instrument_id, side, quantity, price, gross_amount, fee_amount, net_cash_effect, currency_code, sim_date)
      VALUES (@ord1, 1, @acct1, @inst, 'BUY', 10.000000, 1000.0000, 10000.0000, 5.0000, -10000.0000, 'INR', '2026-01-01');
  END;
  CALL sp_wsc_assert(v_failed = 1, 'Expected ck_trade_net_cash failure when fee is omitted from net_cash_effect');

  -- Correct trade insert: net_cash_effect = -(10000 + 5) = -10005.0000
  UPDATE wallet SET available_balance = 89995.0000, version = version + 1 WHERE id = @w1;
  INSERT INTO trade (order_id, fill_seq, trading_account_id, instrument_id, side, quantity, price, gross_amount, fee_amount, net_cash_effect, currency_code, sim_date)
    VALUES (@ord1, 1, @acct1, @inst, 'BUY', 10.000000, 1000.0000, 10000.0000, 5.0000, -10005.0000, 'INR', '2026-01-01');
  SET @tr1 = LAST_INSERT_ID();

  INSERT INTO wallet_ledger (wallet_id, entry_type, amount, balance_after, trade_id, sim_date, memo)
    VALUES (@w1, 'TRADE_BUY', -10005.0000, 89995.0000, @tr1, '2026-01-01', 'Single posting incl fee');

  -- Attempting a second FEE ledger row for the same trade must be rejected by uq_ledger_trade & ck_ledger_trade_entry
  BEGIN
    DECLARE CONTINUE HANDLER FOR SQLEXCEPTION SET v_failed = 1;
    SET v_failed = 0;
    INSERT INTO wallet_ledger (wallet_id, entry_type, amount, balance_after, trade_id, sim_date, memo)
      VALUES (@w1, 'FEE', -5.0000, 89990.0000, @tr1, '2026-01-01', 'Duplicate fee deduction attempt');
  END;
  CALL sp_wsc_assert(v_failed = 1, 'Expected rejection on second ledger row for same trade');

  -- Negative wallet balance must be rejected by ck_wallet_avail
  BEGIN
    DECLARE CONTINUE HANDLER FOR SQLEXCEPTION SET v_failed = 1;
    SET v_failed = 0;
    UPDATE wallet SET available_balance = -1.0000 WHERE id = @w1;
  END;
  CALL sp_wsc_assert(v_failed = 1, 'Expected ck_wallet_avail failure on negative wallet balance');

  -- Check portfolio_snapshot valuation_currency FK (valid + invalid currency rejection)
  INSERT INTO portfolio_snapshot (trading_account_id, sim_date, valuation_currency, cash_balance, holdings_value, net_worth)
    VALUES (@acct1, '2026-01-01', 'INR', 89995.0000, 10000.0000, 99995.0000);
  BEGIN
    DECLARE CONTINUE HANDLER FOR SQLEXCEPTION SET v_failed = 1;
    SET v_failed = 0;
    INSERT INTO portfolio_snapshot (trading_account_id, sim_date, valuation_currency, cash_balance, holdings_value, net_worth)
      VALUES (@acct1, '2026-01-02', 'XYZ', 89995.0000, 10000.0000, 99995.0000);
  END;
  CALL sp_wsc_assert(v_failed = 1, 'Expected FK failure on invalid portfolio_snapshot.valuation_currency');

  -- Check 9: Transaction rollback preserves wallet balance (89995.0000)
  START TRANSACTION;
  UPDATE wallet SET available_balance = 50000.0000 WHERE id = @w1;
  ROLLBACK;
  SELECT available_balance INTO @bal_after_rb FROM wallet WHERE id = @w1;
  CALL sp_wsc_assert(@bal_after_rb = 89995.0000, CONCAT('Expected rollback balance 89995.0000, got ', @bal_after_rb));

  SELECT 'ALL DATABASE VALIDATION CHECKS PASSED' AS result;
END$$

DELIMITER ;

CALL sp_wsc_validate_all();
DROP PROCEDURE sp_wsc_validate_all;
DROP PROCEDURE sp_wsc_assert;

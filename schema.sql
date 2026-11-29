-- =====================================================================
-- Wall Street Challenge  |  schema.sql  |  MySQL 8.0.19+ (InnoDB, utf8mb4)
-- Target database is selected explicitly by the caller (no hardcoded USE wsc):
--   Dev : mysql -u root -p < db/init_dev.sql   (or: mysql -u root -p wsc < schema.sql)
--   Test: mysql -u root -p < db/init_test.sql  (or: mysql -u root -p wsc_test < schema.sql)
-- Running without selecting a database fails safely with ERROR 1046 (No database selected).
-- Conventions: snake_case, singular table names, BIGINT UNSIGNED surrogate keys,
-- money DECIMAL(20,4), price DECIMAL(18,4), quantity DECIMAL(20,6), timestamps DATETIME(3) in UTC.
-- Financial tables use RESTRICT (default) on FKs: nothing in the money path is ever deleted.
-- Append-only tables (grant app user INSERT,SELECT only via db/privileges.sql):
--   wallet_ledger, trade, xp_event, audit_log, portfolio_snapshot, season_result, ai_decision_log.
-- =====================================================================

SET NAMES utf8mb4;

-- ---------------------------------------------------------------------
-- 1. Identity and access
-- ---------------------------------------------------------------------
CREATE TABLE role (
  id          TINYINT UNSIGNED NOT NULL,
  code        VARCHAR(20)  NOT NULL,
  description VARCHAR(120) NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uq_role_code (code)
) ENGINE=InnoDB;

CREATE TABLE app_user (
  id            BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  username      VARCHAR(30)  NOT NULL,
  email         VARCHAR(254) NOT NULL,
  password_hash CHAR(60)     NOT NULL COMMENT 'BCrypt hash, never plaintext',
  role_id       TINYINT UNSIGNED NOT NULL,
  status        ENUM('ACTIVE','SUSPENDED','DELETED') NOT NULL DEFAULT 'ACTIVE',
  last_login_at DATETIME(3) NULL,
  created_at    DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  updated_at    DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (id),
  UNIQUE KEY uq_user_username (username),   -- ci collation: case-insensitive uniqueness
  UNIQUE KEY uq_user_email (email),
  KEY ix_user_role (role_id),
  CONSTRAINT fk_user_role FOREIGN KEY (role_id) REFERENCES role (id),
  CONSTRAINT ck_user_username_len CHECK (CHAR_LENGTH(username) >= 3)
) ENGINE=InnoDB;

CREATE TABLE password_reset_token (
  id         BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  user_id    BIGINT UNSIGNED NOT NULL,
  token_hash CHAR(64)    NOT NULL COMMENT 'SHA-256 of the emailed token; raw token never stored',
  expires_at DATETIME(3) NOT NULL,
  used_at    DATETIME(3) NULL,
  created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY (id),
  UNIQUE KEY uq_prt_token (token_hash),
  KEY ix_prt_user (user_id),
  CONSTRAINT fk_prt_user FOREIGN KEY (user_id) REFERENCES app_user (id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE login_attempt (
  id           BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  identifier   VARCHAR(254) NOT NULL COMMENT 'username or email as typed, lower-cased',
  ip_address   VARCHAR(45)  NOT NULL,
  success      TINYINT(1)   NOT NULL,
  attempted_at DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY (id),
  KEY ix_la_identifier (identifier, attempted_at),
  KEY ix_la_ip (ip_address, attempted_at)
) ENGINE=InnoDB;

CREATE TABLE user_preference (
  user_id    BIGINT UNSIGNED NOT NULL,
  theme      ENUM('LIGHT','DARK') NOT NULL DEFAULT 'DARK',
  locale     VARCHAR(10) NOT NULL DEFAULT 'en-IN',
  timezone   VARCHAR(40) NOT NULL DEFAULT 'Asia/Kolkata',
  updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (user_id),
  CONSTRAINT fk_pref_user FOREIGN KEY (user_id) REFERENCES app_user (id) ON DELETE CASCADE
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------
-- 2. Reference data: currencies, exchanges, instruments
-- ---------------------------------------------------------------------
CREATE TABLE currency (
  code        CHAR(3)     NOT NULL,
  name        VARCHAR(50) NOT NULL,
  symbol      VARCHAR(5)  NOT NULL,
  minor_units TINYINT UNSIGNED NOT NULL DEFAULT 2,
  is_active   TINYINT(1)  NOT NULL DEFAULT 1,
  PRIMARY KEY (code)
) ENGINE=InnoDB;

CREATE TABLE investor_profile (
  user_id           BIGINT UNSIGNED NOT NULL,
  display_name      VARCHAR(50)  NOT NULL,
  bio               VARCHAR(500) NULL,
  risk_tolerance    ENUM('LOW','MEDIUM','HIGH') NOT NULL DEFAULT 'MEDIUM',
  preferred_markets JSON NULL,
  base_currency     CHAR(3) NOT NULL DEFAULT 'INR',
  visibility        ENUM('PUBLIC','PRIVATE') NOT NULL DEFAULT 'PUBLIC',
  created_at        DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  updated_at        DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (user_id),
  KEY ix_profile_ccy (base_currency),
  CONSTRAINT fk_profile_user FOREIGN KEY (user_id) REFERENCES app_user (id) ON DELETE CASCADE,
  CONSTRAINT fk_profile_ccy  FOREIGN KEY (base_currency) REFERENCES currency (code)
) ENGINE=InnoDB;

CREATE TABLE exchange (
  id            SMALLINT UNSIGNED NOT NULL AUTO_INCREMENT,
  code          VARCHAR(10) NOT NULL,
  name          VARCHAR(100) NOT NULL,
  country_code  CHAR(2)  NOT NULL,
  currency_code CHAR(3)  NOT NULL,
  timezone      VARCHAR(40) NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uq_exchange_code (code),
  KEY ix_exchange_ccy (currency_code),
  CONSTRAINT fk_exchange_ccy FOREIGN KEY (currency_code) REFERENCES currency (code)
) ENGINE=InnoDB;

CREATE TABLE data_source (
  id          SMALLINT UNSIGNED NOT NULL AUTO_INCREMENT,
  code        VARCHAR(30)  NOT NULL,
  name        VARCHAR(100) NOT NULL,
  kind        ENUM('CSV_IMPORT','API','SYNTHETIC','MANUAL') NOT NULL,
  description VARCHAR(255) NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uq_data_source_code (code)
) ENGINE=InnoDB;

CREATE TABLE instrument_type (
  id   TINYINT UNSIGNED NOT NULL AUTO_INCREMENT,
  code VARCHAR(20) NOT NULL,
  name VARCHAR(50) NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uq_instrument_type_code (code)
) ENGINE=InnoDB;

CREATE TABLE sector (
  id   SMALLINT UNSIGNED NOT NULL AUTO_INCREMENT,
  name VARCHAR(60) NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uq_sector_name (name)
) ENGINE=InnoDB;

CREATE TABLE instrument (
  id                 BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  symbol             VARCHAR(20)  NOT NULL,
  name               VARCHAR(150) NOT NULL,
  instrument_type_id TINYINT UNSIGNED  NOT NULL,
  exchange_id        SMALLINT UNSIGNED NOT NULL,
  country_code       CHAR(2) NOT NULL,
  currency_code      CHAR(3) NOT NULL COMMENT 'trading currency',
  sector_id          SMALLINT UNSIGNED NULL,
  data_source_id     SMALLINT UNSIGNED NOT NULL,
  is_tradable        TINYINT(1) NOT NULL DEFAULT 1 COMMENT '0 for reference-only indices',
  is_active          TINYINT(1) NOT NULL DEFAULT 1,
  lot_size           INT UNSIGNED NOT NULL DEFAULT 1,
  listing_date       DATE NULL,
  created_at         DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY (id),
  UNIQUE KEY uq_instrument_exch_symbol (exchange_id, symbol),
  KEY ix_instrument_type (instrument_type_id),
  KEY ix_instrument_sector (sector_id),
  KEY ix_instrument_ccy (currency_code),
  KEY ix_instrument_source (data_source_id),
  CONSTRAINT fk_instrument_type   FOREIGN KEY (instrument_type_id) REFERENCES instrument_type (id),
  CONSTRAINT fk_instrument_exch   FOREIGN KEY (exchange_id)        REFERENCES exchange (id),
  CONSTRAINT fk_instrument_ccy    FOREIGN KEY (currency_code)      REFERENCES currency (code),
  CONSTRAINT fk_instrument_sector FOREIGN KEY (sector_id)          REFERENCES sector (id),
  CONSTRAINT fk_instrument_source FOREIGN KEY (data_source_id)     REFERENCES data_source (id)
) ENGINE=InnoDB;

CREATE TABLE benchmark (
  id            SMALLINT UNSIGNED NOT NULL AUTO_INCREMENT,
  code          VARCHAR(20)  NOT NULL,
  name          VARCHAR(100) NOT NULL,
  instrument_id BIGINT UNSIGNED NOT NULL COMMENT 'index instrument whose history is the benchmark',
  PRIMARY KEY (id),
  UNIQUE KEY uq_benchmark_code (code),
  KEY ix_benchmark_instrument (instrument_id),
  CONSTRAINT fk_benchmark_instrument FOREIGN KEY (instrument_id) REFERENCES instrument (id)
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------
-- 3. Historical data (CSV imports; real data only, source attributed)
-- ---------------------------------------------------------------------
CREATE TABLE import_batch (
  id             BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  data_source_id SMALLINT UNSIGNED NOT NULL,
  file_name      VARCHAR(255) NOT NULL,
  status         ENUM('RUNNING','COMPLETED','FAILED') NOT NULL DEFAULT 'RUNNING',
  rows_read      INT UNSIGNED NOT NULL DEFAULT 0,
  rows_inserted  INT UNSIGNED NOT NULL DEFAULT 0,
  rows_rejected  INT UNSIGNED NOT NULL DEFAULT 0,
  error_summary  TEXT NULL,
  imported_by    BIGINT UNSIGNED NULL,
  started_at     DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  finished_at    DATETIME(3) NULL,
  PRIMARY KEY (id),
  KEY ix_import_source (data_source_id),
  KEY ix_import_user (imported_by),
  CONSTRAINT fk_import_source FOREIGN KEY (data_source_id) REFERENCES data_source (id),
  CONSTRAINT fk_import_user   FOREIGN KEY (imported_by)    REFERENCES app_user (id)
) ENGINE=InnoDB;

CREATE TABLE price_history (
  id              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  instrument_id   BIGINT UNSIGNED NOT NULL,
  price_date      DATE NOT NULL,
  open_price      DECIMAL(18,4) NOT NULL,
  high_price      DECIMAL(18,4) NOT NULL,
  low_price       DECIMAL(18,4) NOT NULL,
  close_price     DECIMAL(18,4) NOT NULL,
  adj_close_price DECIMAL(18,4) NULL,
  volume          BIGINT UNSIGNED NOT NULL DEFAULT 0,
  data_source_id  SMALLINT UNSIGNED NOT NULL,
  is_adjusted     TINYINT(1) NOT NULL DEFAULT 0,
  import_batch_id BIGINT UNSIGNED NULL,
  imported_at     DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY (id),
  UNIQUE KEY uq_price_history (instrument_id, price_date),
  KEY ix_ph_source (data_source_id),
  KEY ix_ph_batch (import_batch_id),
  CONSTRAINT fk_ph_instrument FOREIGN KEY (instrument_id)   REFERENCES instrument (id),
  CONSTRAINT fk_ph_source     FOREIGN KEY (data_source_id)  REFERENCES data_source (id),
  CONSTRAINT fk_ph_batch      FOREIGN KEY (import_batch_id) REFERENCES import_batch (id),
  CONSTRAINT ck_ph_low_pos     CHECK (low_price > 0),
  CONSTRAINT ck_ph_adj_pos     CHECK (adj_close_price IS NULL OR adj_close_price > 0),
  CONSTRAINT ck_ph_open_range  CHECK (low_price <= open_price  AND open_price  <= high_price),
  CONSTRAINT ck_ph_close_range CHECK (low_price <= close_price AND close_price <= high_price)
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------
-- 4. Simulation: price paths, simulations, sessions, events
-- ---------------------------------------------------------------------
CREATE TABLE price_path (
  id                 BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  kind               ENUM('WORLD','PRACTICE') NOT NULL,
  seed               BIGINT NOT NULL,
  base_date          DATE NOT NULL COMMENT 'first simulated date (day after last historical bar used)',
  max_generated_date DATE NULL,
  generator_version  VARCHAR(20) NOT NULL DEFAULT 'gbm-v1',
  status             ENUM('ACTIVE','RETIRED') NOT NULL DEFAULT 'ACTIVE',
  created_at         DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY (id),
  KEY ix_path_kind_status (kind, status)
) ENGINE=InnoDB;

CREATE TABLE price_path_bar (
  price_path_id BIGINT UNSIGNED NOT NULL,
  instrument_id BIGINT UNSIGNED NOT NULL,
  bar_date      DATE NOT NULL,
  open_price    DECIMAL(18,4) NOT NULL,
  high_price    DECIMAL(18,4) NOT NULL,
  low_price     DECIMAL(18,4) NOT NULL,
  close_price   DECIMAL(18,4) NOT NULL,
  volume        BIGINT UNSIGNED NOT NULL DEFAULT 0,
  PRIMARY KEY (price_path_id, instrument_id, bar_date),
  KEY ix_ppb_instrument (instrument_id),
  CONSTRAINT fk_ppb_path       FOREIGN KEY (price_path_id) REFERENCES price_path (id),
  CONSTRAINT fk_ppb_instrument FOREIGN KEY (instrument_id) REFERENCES instrument (id),
  CONSTRAINT ck_ppb_low_pos     CHECK (low_price > 0),
  CONSTRAINT ck_ppb_open_range  CHECK (low_price <= open_price  AND open_price  <= high_price),
  CONSTRAINT ck_ppb_close_range CHECK (low_price <= close_price AND close_price <= high_price)
) ENGINE=InnoDB;

CREATE TABLE market_event (
  id            BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  price_path_id BIGINT UNSIGNED NOT NULL,
  event_date    DATE NOT NULL,
  scope         ENUM('MARKET','SECTOR','INSTRUMENT') NOT NULL,
  sector_id     SMALLINT UNSIGNED NULL,
  instrument_id BIGINT UNSIGNED NULL,
  impact_pct    DECIMAL(7,4) NOT NULL COMMENT 'one-off return shock applied on event_date, e.g. -3.5000',
  duration_days SMALLINT UNSIGNED NOT NULL DEFAULT 1,
  headline      VARCHAR(200) NOT NULL,
  is_synthetic  TINYINT(1) NOT NULL DEFAULT 1,
  created_at    DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY (id),
  KEY ix_event_path_date (price_path_id, event_date),
  KEY ix_event_sector (sector_id),
  KEY ix_event_instrument (instrument_id),
  CONSTRAINT fk_event_path       FOREIGN KEY (price_path_id) REFERENCES price_path (id),
  CONSTRAINT fk_event_sector     FOREIGN KEY (sector_id)     REFERENCES sector (id),
  CONSTRAINT fk_event_instrument FOREIGN KEY (instrument_id) REFERENCES instrument (id),
  CONSTRAINT ck_event_scope CHECK (
    (scope = 'MARKET'     AND sector_id IS NULL     AND instrument_id IS NULL) OR
    (scope = 'SECTOR'     AND sector_id IS NOT NULL AND instrument_id IS NULL) OR
    (scope = 'INSTRUMENT' AND instrument_id IS NOT NULL))
) ENGINE=InnoDB;

CREATE TABLE simulation (
  id               BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  kind             ENUM('CAREER','PRACTICE') NOT NULL,
  user_id          BIGINT UNSIGNED NOT NULL,
  price_path_id    BIGINT UNSIGNED NOT NULL,
  sim_date         DATE NOT NULL COMMENT 'current simulated trading day',
  speed_days       TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT 'default days per advance step',
  status           ENUM('ACTIVE','PAUSED','COMPLETED','RESET') NOT NULL DEFAULT 'ACTIVE',
  version          INT UNSIGNED NOT NULL DEFAULT 0,
  last_advanced_at DATETIME(3) NULL,
  created_at       DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  active_key       TINYINT AS (IF(status IN ('ACTIVE','PAUSED'), 1, NULL)) STORED,
  PRIMARY KEY (id),
  UNIQUE KEY uq_sim_one_active (user_id, kind, active_key),
  UNIQUE KEY uq_sim_id_user (id, user_id),                     -- target of ownership composite FKs
  KEY ix_sim_path (price_path_id),
  CONSTRAINT fk_sim_user FOREIGN KEY (user_id)       REFERENCES app_user (id),
  CONSTRAINT fk_sim_path FOREIGN KEY (price_path_id) REFERENCES price_path (id)
) ENGINE=InnoDB;

CREATE TABLE market_session (
  id                 BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  simulation_id      BIGINT UNSIGNED NOT NULL,
  session_date       DATE NOT NULL,
  state              ENUM('OPEN','CLOSED') NOT NULL DEFAULT 'OPEN',
  advance_request_id CHAR(36) NULL COMMENT 'idempotency key of the advance call that opened it',
  opened_at          DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  closed_at          DATETIME(3) NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uq_session_sim_date (simulation_id, session_date),
  UNIQUE KEY uq_session_request (simulation_id, advance_request_id),
  CONSTRAINT fk_session_sim FOREIGN KEY (simulation_id) REFERENCES simulation (id)
) ENGINE=InnoDB;

CREATE TABLE market_snapshot (
  simulation_id  BIGINT UNSIGNED NOT NULL,
  session_date   DATE NOT NULL,
  regime         ENUM('BULL','BEAR','SIDEWAYS','VOLATILE') NOT NULL DEFAULT 'SIDEWAYS',
  advancers      SMALLINT UNSIGNED NOT NULL DEFAULT 0,
  decliners      SMALLINT UNSIGNED NOT NULL DEFAULT 0,
  avg_return_pct DECIMAL(12,6) NULL,
  PRIMARY KEY (simulation_id, session_date),
  CONSTRAINT fk_msnap_sim FOREIGN KEY (simulation_id) REFERENCES simulation (id)
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------
-- 5. Progression reference and AI personas
-- ---------------------------------------------------------------------
CREATE TABLE investor_level (
  level_no   SMALLINT UNSIGNED NOT NULL,
  rank_title VARCHAR(50) NOT NULL,
  min_xp     BIGINT UNSIGNED NOT NULL,
  unlocks    VARCHAR(200) NULL,
  PRIMARY KEY (level_no),
  UNIQUE KEY uq_level_min_xp (min_xp)
) ENGINE=InnoDB;

CREATE TABLE ai_persona (
  id               SMALLINT UNSIGNED NOT NULL AUTO_INCREMENT,
  code             VARCHAR(30)  NOT NULL,
  name             VARCHAR(60)  NOT NULL,
  strategy_code    VARCHAR(30)  NOT NULL,
  risk_tolerance   ENUM('LOW','MEDIUM','HIGH') NOT NULL,
  description      VARCHAR(255) NOT NULL,
  starting_capital DECIMAL(20,4) NOT NULL DEFAULT 1000000.0000,
  unlock_level     SMALLINT UNSIGNED NOT NULL DEFAULT 1,
  params           JSON NULL,
  is_active        TINYINT(1) NOT NULL DEFAULT 1,
  PRIMARY KEY (id),
  UNIQUE KEY uq_persona_code (code),
  KEY ix_persona_unlock (unlock_level),
  CONSTRAINT fk_persona_unlock FOREIGN KEY (unlock_level) REFERENCES investor_level (level_no),
  CONSTRAINT ck_persona_capital CHECK (starting_capital > 0)
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------
-- 6. Trading accounts, career, wallets, ledger
-- ---------------------------------------------------------------------
CREATE TABLE trading_account (
  id            BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  account_type  VARCHAR(10) NOT NULL,
  user_id       BIGINT UNSIGNED NULL,
  ai_persona_id SMALLINT UNSIGNED NULL,
  simulation_id BIGINT UNSIGNED NOT NULL,
  base_currency CHAR(3) NOT NULL DEFAULT 'INR',
  status        ENUM('ACTIVE','CLOSED') NOT NULL DEFAULT 'ACTIVE',
  created_at    DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  owner_key     VARCHAR(12) AS (IF(ai_persona_id IS NULL, 'P', CONCAT('A', ai_persona_id))) STORED,
  PRIMARY KEY (id),
  UNIQUE KEY uq_account_type (id, account_type),               -- target of season_participation composite FK
  UNIQUE KEY uq_account_owner_sim (id, account_type, user_id, simulation_id), -- target of career ownership FK
  UNIQUE KEY uq_account_sim_owner (simulation_id, owner_key),  -- one player + one per persona per simulation
  KEY ix_account_user (user_id),
  KEY ix_account_persona (ai_persona_id),
  KEY ix_account_ccy (base_currency),
  KEY ix_account_sim_user (simulation_id, user_id),
  CONSTRAINT fk_account_user     FOREIGN KEY (user_id)       REFERENCES app_user (id),
  CONSTRAINT fk_account_persona  FOREIGN KEY (ai_persona_id) REFERENCES ai_persona (id),
  CONSTRAINT fk_account_sim      FOREIGN KEY (simulation_id) REFERENCES simulation (id),
  -- Enforces that non-AI accounts (user_id NOT NULL) match their simulation's owner.
  -- AI accounts have user_id NULL (enforced by ck_account_owner), so InnoDB skips this composite check for AI rows while fk_account_sim still checks simulation_id.
  CONSTRAINT fk_account_sim_user FOREIGN KEY (simulation_id, user_id) REFERENCES simulation (id, user_id),
  CONSTRAINT fk_account_ccy      FOREIGN KEY (base_currency) REFERENCES currency (code),
  CONSTRAINT ck_account_type CHECK (account_type IN ('CAREER','PRACTICE','AI')),
  CONSTRAINT ck_account_owner CHECK (
    (account_type = 'AI' AND ai_persona_id IS NOT NULL AND user_id IS NULL) OR
    (account_type <> 'AI' AND ai_persona_id IS NULL AND user_id IS NOT NULL))
) ENGINE=InnoDB;

CREATE TABLE career (
  id                 BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  user_id            BIGINT UNSIGNED NOT NULL,
  simulation_id      BIGINT UNSIGNED NOT NULL,
  trading_account_id BIGINT UNSIGNED NOT NULL,
  account_type       VARCHAR(10) NOT NULL DEFAULT 'CAREER',
  status             ENUM('ACTIVE','SUSPENDED','CLOSED') NOT NULL DEFAULT 'ACTIVE',
  starting_balance   DECIMAL(20,4) NOT NULL,
  xp                 BIGINT UNSIGNED NOT NULL DEFAULT 0,
  level_no           SMALLINT UNSIGNED NOT NULL DEFAULT 1,
  total_trades       INT UNSIGNED NOT NULL DEFAULT 0 COMMENT 'cache, derivable from trade',
  winning_sells      INT UNSIGNED NOT NULL DEFAULT 0 COMMENT 'cache, derivable from trade',
  losing_sells       INT UNSIGNED NOT NULL DEFAULT 0 COMMENT 'cache, derivable from trade',
  peak_net_worth     DECIMAL(20,4) NULL COMMENT 'cache, derivable from portfolio_snapshot',
  created_at         DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  updated_at         DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (id),
  UNIQUE KEY uq_career_user (user_id),
  UNIQUE KEY uq_career_sim (simulation_id),
  UNIQUE KEY uq_career_account (trading_account_id),
  KEY ix_career_level (level_no),
  KEY ix_career_sim_user (simulation_id, user_id),
  KEY ix_career_acct_owner (trading_account_id, account_type, user_id, simulation_id),
  CONSTRAINT fk_career_user          FOREIGN KEY (user_id)       REFERENCES app_user (id),
  CONSTRAINT fk_career_sim           FOREIGN KEY (simulation_id) REFERENCES simulation (id),
  CONSTRAINT fk_career_sim_user      FOREIGN KEY (simulation_id, user_id) REFERENCES simulation (id, user_id),
  CONSTRAINT fk_career_level         FOREIGN KEY (level_no)      REFERENCES investor_level (level_no),
  CONSTRAINT fk_career_account_owner FOREIGN KEY (trading_account_id, account_type, user_id, simulation_id)
    REFERENCES trading_account (id, account_type, user_id, simulation_id),
  CONSTRAINT ck_career_type CHECK (account_type = 'CAREER'),
  CONSTRAINT ck_career_start CHECK (starting_balance > 0)
) ENGINE=InnoDB;

CREATE TABLE wallet (
  id                 BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  trading_account_id BIGINT UNSIGNED NOT NULL,
  currency_code      CHAR(3) NOT NULL,
  available_balance  DECIMAL(20,4) NOT NULL DEFAULT 0,
  reserved_balance   DECIMAL(20,4) NOT NULL DEFAULT 0,
  version            INT UNSIGNED NOT NULL DEFAULT 0,
  created_at         DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  updated_at         DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (id),
  UNIQUE KEY uq_wallet_account_ccy (trading_account_id, currency_code),
  KEY ix_wallet_ccy (currency_code),
  CONSTRAINT fk_wallet_account FOREIGN KEY (trading_account_id) REFERENCES trading_account (id),
  CONSTRAINT fk_wallet_ccy     FOREIGN KEY (currency_code)      REFERENCES currency (code),
  CONSTRAINT ck_wallet_avail    CHECK (available_balance >= 0),
  CONSTRAINT ck_wallet_reserved CHECK (reserved_balance >= 0)
) ENGINE=InnoDB;

CREATE TABLE fx_rate (
  id             BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  base_currency  CHAR(3) NOT NULL,
  quote_currency CHAR(3) NOT NULL,
  rate_date      DATE NOT NULL,
  rate           DECIMAL(18,8) NOT NULL,
  data_source_id SMALLINT UNSIGNED NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uq_fx_rate (base_currency, quote_currency, rate_date),
  KEY ix_fxr_quote (quote_currency),
  KEY ix_fxr_source (data_source_id),
  CONSTRAINT fk_fxr_base   FOREIGN KEY (base_currency)  REFERENCES currency (code),
  CONSTRAINT fk_fxr_quote  FOREIGN KEY (quote_currency) REFERENCES currency (code),
  CONSTRAINT fk_fxr_source FOREIGN KEY (data_source_id) REFERENCES data_source (id),
  CONSTRAINT ck_fxr_rate CHECK (rate > 0),
  CONSTRAINT ck_fxr_pair CHECK (base_currency <> quote_currency)
) ENGINE=InnoDB;

CREATE TABLE fx_conversion (
  id                 BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  trading_account_id BIGINT UNSIGNED NOT NULL,
  from_currency      CHAR(3) NOT NULL,
  to_currency        CHAR(3) NOT NULL,
  from_amount        DECIMAL(20,4) NOT NULL,
  to_amount          DECIMAL(20,4) NOT NULL,
  rate               DECIMAL(18,8) NOT NULL,
  fee_amount         DECIMAL(20,4) NOT NULL DEFAULT 0,
  sim_date           DATE NOT NULL,
  created_at         DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY (id),
  KEY ix_fxc_account (trading_account_id),
  KEY ix_fxc_from (from_currency),
  KEY ix_fxc_to (to_currency),
  CONSTRAINT fk_fxc_account FOREIGN KEY (trading_account_id) REFERENCES trading_account (id),
  CONSTRAINT fk_fxc_from    FOREIGN KEY (from_currency) REFERENCES currency (code),
  CONSTRAINT fk_fxc_to      FOREIGN KEY (to_currency)   REFERENCES currency (code),
  CONSTRAINT ck_fxc_amounts CHECK (from_amount > 0 AND to_amount > 0 AND rate > 0 AND fee_amount >= 0)
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------
-- 7. Orders, trades, ledger, holdings, snapshots
-- ---------------------------------------------------------------------
CREATE TABLE trade_order (
  id                 BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  trading_account_id BIGINT UNSIGNED NOT NULL,
  instrument_id      BIGINT UNSIGNED NOT NULL,
  side               ENUM('BUY','SELL') NOT NULL,
  order_type         ENUM('MARKET','LIMIT','STOP_LOSS','TAKE_PROFIT','TRAILING_STOP') NOT NULL DEFAULT 'MARKET',
  quantity           DECIMAL(20,6) NOT NULL,
  limit_price        DECIMAL(18,4) NULL,
  trigger_price      DECIMAL(18,4) NULL,
  parent_order_id    BIGINT UNSIGNED NULL COMMENT 'bracket / OCO parent (future)',
  time_in_force      ENUM('DAY','GTC') NOT NULL DEFAULT 'DAY',
  status             ENUM('PENDING','OPEN','PARTIALLY_FILLED','FILLED','CANCELLED','REJECTED') NOT NULL DEFAULT 'PENDING',
  filled_quantity    DECIMAL(20,6) NOT NULL DEFAULT 0,
  avg_fill_price     DECIMAL(18,4) NULL,
  fee_total          DECIMAL(20,4) NOT NULL DEFAULT 0,
  rejection_reason   VARCHAR(255) NULL,
  client_request_id  CHAR(36) NOT NULL COMMENT 'idempotency key (UUID)',
  placed_by          ENUM('PLAYER','AI','SYSTEM') NOT NULL DEFAULT 'PLAYER',
  sim_date           DATE NOT NULL,
  created_at         DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  executed_at        DATETIME(3) NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uq_order_idempotency (trading_account_id, client_request_id),
  UNIQUE KEY uq_order_trade_consistency (id, trading_account_id, instrument_id, side),
  KEY ix_order_account_created (trading_account_id, created_at),
  KEY ix_order_account_status (trading_account_id, status),
  KEY ix_order_instrument (instrument_id),
  KEY ix_order_parent (parent_order_id),
  CONSTRAINT fk_order_account    FOREIGN KEY (trading_account_id) REFERENCES trading_account (id),
  CONSTRAINT fk_order_instrument FOREIGN KEY (instrument_id)      REFERENCES instrument (id),
  CONSTRAINT fk_order_parent     FOREIGN KEY (parent_order_id)    REFERENCES trade_order (id),
  CONSTRAINT ck_order_qty     CHECK (quantity > 0),
  CONSTRAINT ck_order_filled  CHECK (filled_quantity >= 0 AND filled_quantity <= quantity),
  CONSTRAINT ck_order_fee     CHECK (fee_total >= 0),
  CONSTRAINT ck_order_limit   CHECK (order_type <> 'LIMIT' OR limit_price IS NOT NULL),
  CONSTRAINT ck_order_trigger CHECK (order_type NOT IN ('STOP_LOSS','TAKE_PROFIT','TRAILING_STOP') OR trigger_price IS NOT NULL),
  CONSTRAINT ck_order_reject  CHECK (status <> 'REJECTED' OR rejection_reason IS NOT NULL)
) ENGINE=InnoDB;

CREATE TABLE trade (
  id                 BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  order_id           BIGINT UNSIGNED NOT NULL,
  fill_seq           SMALLINT UNSIGNED NOT NULL DEFAULT 1,
  trading_account_id BIGINT UNSIGNED NOT NULL,
  instrument_id      BIGINT UNSIGNED NOT NULL,
  side               ENUM('BUY','SELL') NOT NULL,
  quantity           DECIMAL(20,6) NOT NULL,
  price              DECIMAL(18,4) NOT NULL,
  gross_amount       DECIMAL(20,4) NOT NULL,
  fee_amount         DECIMAL(20,4) NOT NULL DEFAULT 0,
  net_cash_effect    DECIMAL(20,4) NOT NULL COMMENT 'complete signed cash effect incl. fee: BUY = -(gross+fee), SELL = +(gross-fee)',
  realized_pnl       DECIMAL(20,4) NULL COMMENT 'set on SELL only; net of fee',
  currency_code      CHAR(3) NOT NULL,
  sim_date           DATE NOT NULL,
  executed_at        DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY (id),
  UNIQUE KEY uq_trade_order_fill (order_id, fill_seq),
  KEY ix_trade_order_consistency (order_id, trading_account_id, instrument_id, side),
  KEY ix_trade_account_exec (trading_account_id, executed_at),
  KEY ix_trade_account_inst (trading_account_id, instrument_id),
  KEY ix_trade_instrument (instrument_id),
  KEY ix_trade_ccy (currency_code),
  CONSTRAINT fk_trade_order_consistency FOREIGN KEY (order_id, trading_account_id, instrument_id, side)
    REFERENCES trade_order (id, trading_account_id, instrument_id, side),
  CONSTRAINT fk_trade_account    FOREIGN KEY (trading_account_id) REFERENCES trading_account (id),
  CONSTRAINT fk_trade_instrument FOREIGN KEY (instrument_id)      REFERENCES instrument (id),
  CONSTRAINT fk_trade_ccy        FOREIGN KEY (currency_code)      REFERENCES currency (code),
  CONSTRAINT ck_trade_qty      CHECK (quantity > 0),
  CONSTRAINT ck_trade_price    CHECK (price > 0),
  CONSTRAINT ck_trade_gross    CHECK (gross_amount > 0),
  CONSTRAINT ck_trade_fee      CHECK (fee_amount >= 0),
  CONSTRAINT ck_trade_net_cash CHECK (
    (side = 'BUY'  AND net_cash_effect = -(gross_amount + fee_amount)) OR
    (side = 'SELL' AND net_cash_effect =  (gross_amount - fee_amount))),
  CONSTRAINT ck_trade_pnl_side CHECK (side = 'SELL' OR realized_pnl IS NULL)
) ENGINE=InnoDB;

CREATE TABLE wallet_ledger (
  id               BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  wallet_id        BIGINT UNSIGNED NOT NULL,
  entry_type       ENUM('INITIAL_FUNDING','TRADE_BUY','TRADE_SELL','FEE','FX_DEBIT','FX_CREDIT',
                        'RESERVE','RELEASE','RESET','ADJUSTMENT') NOT NULL,
  amount           DECIMAL(20,4) NOT NULL COMMENT 'signed change to available_balance; trade entries equal trade.net_cash_effect (single posting incl. fee)',
  balance_after    DECIMAL(20,4) NOT NULL COMMENT 'available_balance after this entry',
  trade_id         BIGINT UNSIGNED NULL,
  fx_conversion_id BIGINT UNSIGNED NULL,
  sim_date         DATE NULL,
  memo             VARCHAR(255) NULL,
  created_at       DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY (id),
  -- At most one ledger row per (wallet_id, trade_id) when trade_id is NOT NULL.
  -- Prevents posting a second cash deduction (e.g. a separate FEE row) for a trade whose net_cash_effect already includes fees.
  UNIQUE KEY uq_ledger_trade (wallet_id, trade_id),
  KEY ix_ledger_wallet (wallet_id, id),
  KEY ix_ledger_trade (trade_id),
  KEY ix_ledger_fx (fx_conversion_id),
  CONSTRAINT fk_ledger_wallet FOREIGN KEY (wallet_id)        REFERENCES wallet (id),
  CONSTRAINT fk_ledger_trade  FOREIGN KEY (trade_id)         REFERENCES trade (id),
  CONSTRAINT fk_ledger_fx     FOREIGN KEY (fx_conversion_id) REFERENCES fx_conversion (id),
  CONSTRAINT ck_ledger_amount       CHECK (amount <> 0),
  CONSTRAINT ck_ledger_balance      CHECK (balance_after >= 0),
  CONSTRAINT ck_ledger_trade_entry  CHECK (trade_id IS NULL OR entry_type IN ('TRADE_BUY','TRADE_SELL')),
  CONSTRAINT ck_ledger_buy_sign     CHECK (entry_type <> 'TRADE_BUY' OR amount < 0),
  CONSTRAINT ck_ledger_funding_sign CHECK (entry_type <> 'INITIAL_FUNDING' OR amount > 0),
  CONSTRAINT ck_ledger_fx_sign      CHECK (
    (entry_type <> 'FX_DEBIT'  OR amount < 0) AND
    (entry_type <> 'FX_CREDIT' OR amount > 0))
) ENGINE=InnoDB;

CREATE TABLE holding (
  id                 BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  trading_account_id BIGINT UNSIGNED NOT NULL,
  instrument_id      BIGINT UNSIGNED NOT NULL,
  quantity           DECIMAL(20,6) NOT NULL DEFAULT 0,
  cost_basis_total   DECIMAL(20,4) NOT NULL DEFAULT 0 COMMENT 'weighted-average cost: avg = total / quantity; buy fees capitalised',
  realized_pnl       DECIMAL(20,4) NOT NULL DEFAULT 0,
  version            INT UNSIGNED NOT NULL DEFAULT 0,
  updated_at         DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (id),
  UNIQUE KEY uq_holding_account_inst (trading_account_id, instrument_id),
  KEY ix_holding_instrument (instrument_id),
  CONSTRAINT fk_holding_account    FOREIGN KEY (trading_account_id) REFERENCES trading_account (id),
  CONSTRAINT fk_holding_instrument FOREIGN KEY (instrument_id)      REFERENCES instrument (id),
  CONSTRAINT ck_holding_qty  CHECK (quantity >= 0),
  CONSTRAINT ck_holding_cost CHECK (cost_basis_total >= 0 AND (quantity > 0 OR cost_basis_total = 0))
) ENGINE=InnoDB;

CREATE TABLE portfolio_snapshot (
  trading_account_id BIGINT UNSIGNED NOT NULL,
  sim_date           DATE NOT NULL,
  valuation_currency CHAR(3) NOT NULL DEFAULT 'INR' COMMENT 'currency in which cash_balance, holdings_value, net_worth, and PnL are denominated',
  cash_balance       DECIMAL(20,4) NOT NULL,
  holdings_value     DECIMAL(20,4) NOT NULL,
  net_worth          DECIMAL(20,4) NOT NULL,
  realized_pnl       DECIMAL(20,4) NOT NULL DEFAULT 0,
  unrealized_pnl     DECIMAL(20,4) NOT NULL DEFAULT 0,
  created_at         DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY (trading_account_id, sim_date),
  KEY ix_psnap_ccy (valuation_currency),
  CONSTRAINT fk_psnap_account  FOREIGN KEY (trading_account_id) REFERENCES trading_account (id),
  CONSTRAINT fk_psnap_ccy      FOREIGN KEY (valuation_currency) REFERENCES currency (code),
  CONSTRAINT ck_psnap_networth CHECK (net_worth = cash_balance + holdings_value)
) ENGINE=InnoDB;

CREATE TABLE ai_decision_log (
  id                 BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  trading_account_id BIGINT UNSIGNED NOT NULL,
  sim_date           DATE NOT NULL,
  instrument_id      BIGINT UNSIGNED NULL,
  decision           ENUM('BUY','SELL','HOLD') NOT NULL,
  rationale          VARCHAR(255) NOT NULL,
  order_id           BIGINT UNSIGNED NULL,
  created_at         DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY (id),
  KEY ix_aidl_account_date (trading_account_id, sim_date),
  KEY ix_aidl_instrument (instrument_id),
  KEY ix_aidl_order (order_id),
  CONSTRAINT fk_aidl_account    FOREIGN KEY (trading_account_id) REFERENCES trading_account (id),
  CONSTRAINT fk_aidl_instrument FOREIGN KEY (instrument_id)      REFERENCES instrument (id),
  CONSTRAINT fk_aidl_order      FOREIGN KEY (order_id)           REFERENCES trade_order (id)
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------
-- 8. Seasons, results, XP, achievements
-- ---------------------------------------------------------------------
CREATE TABLE season (
  id            SMALLINT UNSIGNED NOT NULL AUTO_INCREMENT,
  season_no     SMALLINT UNSIGNED NOT NULL,
  name          VARCHAR(80) NOT NULL,
  price_path_id BIGINT UNSIGNED NOT NULL COMMENT 'the WORLD path whose dates define the window',
  start_date    DATE NOT NULL,
  end_date      DATE NOT NULL,
  status        ENUM('UPCOMING','ACTIVE','CLOSED') NOT NULL DEFAULT 'UPCOMING',
  closed_at     DATETIME(3) NULL COMMENT 'UTC timestamp when season closed and final global results locked',
  closed_by     BIGINT UNSIGNED NULL,
  created_at    DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY (id),
  UNIQUE KEY uq_season_no (season_no),
  KEY ix_season_path_dates (price_path_id, start_date, end_date),
  KEY ix_season_closed_by (closed_by),
  CONSTRAINT fk_season_path      FOREIGN KEY (price_path_id) REFERENCES price_path (id),
  CONSTRAINT fk_season_closed_by FOREIGN KEY (closed_by)     REFERENCES app_user (id),
  CONSTRAINT ck_season_dates CHECK (end_date > start_date)
) ENGINE=InnoDB;

CREATE TABLE season_participation (
  id                 BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  season_id          SMALLINT UNSIGNED NOT NULL,
  trading_account_id BIGINT UNSIGNED NOT NULL,
  account_type       VARCHAR(10) NOT NULL,
  start_net_worth    DECIMAL(20,4) NOT NULL,
  current_net_worth  DECIMAL(20,4) NOT NULL,
  end_net_worth      DECIMAL(20,4) NULL,
  return_pct         DECIMAL(12,6) NULL,
  max_drawdown_pct   DECIMAL(12,6) NULL,
  volatility_pct     DECIMAL(12,6) NULL,
  sharpe_ratio       DECIMAL(12,6) NULL,
  consistency_pct    DECIMAL(12,6) NULL,
  trade_count        INT UNSIGNED NOT NULL DEFAULT 0,
  winning_sells      INT UNSIGNED NOT NULL DEFAULT 0,
  losing_sells       INT UNSIGNED NOT NULL DEFAULT 0,
  status             ENUM('ACTIVE','FINALIZED') NOT NULL DEFAULT 'ACTIVE',
  joined_sim_date    DATE NULL COMMENT 'simulated trading date when this account entered the season',
  finalized_sim_date DATE NULL COMMENT 'simulated trading date when this participation finalized',
  joined_at          DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  finalized_at       DATETIME(3) NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uq_participation (season_id, trading_account_id),
  KEY ix_part_account (trading_account_id),
  KEY ix_part_season_status_return (season_id, status, return_pct),
  CONSTRAINT fk_part_season FOREIGN KEY (season_id) REFERENCES season (id),
  CONSTRAINT fk_part_account_type FOREIGN KEY (trading_account_id, account_type)
    REFERENCES trading_account (id, account_type),
  CONSTRAINT ck_part_type  CHECK (account_type IN ('CAREER','AI')),   -- practice can never rank
  CONSTRAINT ck_part_start CHECK (start_net_worth > 0)
) ENGINE=InnoDB;

CREATE TABLE season_result (
  id               BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  season_id        SMALLINT UNSIGNED NOT NULL,
  participation_id BIGINT UNSIGNED NOT NULL,
  cohort           ENUM('CAREER_LEAGUE','GLOBAL') NOT NULL,
  category         ENUM('NET_WORTH','RETURN','RISK_ADJUSTED','ACCURACY','CONSISTENCY') NOT NULL,
  rank_no          INT UNSIGNED NOT NULL,
  score            DECIMAL(20,6) NOT NULL,
  finalized_at     DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY (id),
  UNIQUE KEY uq_result (participation_id, cohort, category),
  KEY ix_result_rank (season_id, cohort, category, rank_no),
  CONSTRAINT fk_result_season FOREIGN KEY (season_id)        REFERENCES season (id),
  CONSTRAINT fk_result_part   FOREIGN KEY (participation_id) REFERENCES season_participation (id),
  CONSTRAINT ck_result_rank CHECK (rank_no >= 1)
) ENGINE=InnoDB;

CREATE TABLE xp_event (
  id         BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  career_id  BIGINT UNSIGNED NOT NULL,
  delta      INT NOT NULL,
  reason     VARCHAR(40) NOT NULL,
  ref_type   VARCHAR(30) NULL,
  ref_id     BIGINT UNSIGNED NULL,
  created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY (id),
  KEY ix_xp_career (career_id, id),
  CONSTRAINT fk_xp_career FOREIGN KEY (career_id) REFERENCES career (id),
  CONSTRAINT ck_xp_delta CHECK (delta <> 0)
) ENGINE=InnoDB;

CREATE TABLE achievement (
  id          SMALLINT UNSIGNED NOT NULL AUTO_INCREMENT,
  code        VARCHAR(40)  NOT NULL,
  name        VARCHAR(80)  NOT NULL,
  description VARCHAR(255) NOT NULL,
  xp_reward   INT UNSIGNED NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uq_achievement_code (code)
) ENGINE=InnoDB;

CREATE TABLE career_achievement (
  career_id      BIGINT UNSIGNED NOT NULL,
  achievement_id SMALLINT UNSIGNED NOT NULL,
  unlocked_at    DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY (career_id, achievement_id),
  KEY ix_ca_achievement (achievement_id),
  CONSTRAINT fk_ca_career      FOREIGN KEY (career_id)      REFERENCES career (id),
  CONSTRAINT fk_ca_achievement FOREIGN KEY (achievement_id) REFERENCES achievement (id)
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------
-- 9. System
-- ---------------------------------------------------------------------
CREATE TABLE system_setting (
  setting_key   VARCHAR(64)  NOT NULL,
  setting_value VARCHAR(255) NOT NULL,
  description   VARCHAR(255) NULL,
  updated_by    BIGINT UNSIGNED NULL,
  updated_at    DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (setting_key),
  KEY ix_setting_user (updated_by),
  CONSTRAINT fk_setting_user FOREIGN KEY (updated_by) REFERENCES app_user (id)
) ENGINE=InnoDB;

CREATE TABLE audit_log (
  id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  user_id     BIGINT UNSIGNED NULL,
  action      VARCHAR(50) NOT NULL,
  entity_type VARCHAR(40) NULL,
  entity_id   VARCHAR(64) NULL,
  details     JSON NULL,
  ip_address  VARCHAR(45) NULL,
  created_at  DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY (id),
  KEY ix_audit_user (user_id, created_at),
  KEY ix_audit_entity (entity_type, entity_id),
  CONSTRAINT fk_audit_user FOREIGN KEY (user_id) REFERENCES app_user (id) ON DELETE SET NULL
) ENGINE=InnoDB;

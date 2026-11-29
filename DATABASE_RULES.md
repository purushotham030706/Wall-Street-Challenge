# Wall Street Challenge — Database Rules & Operational Specification

Target stack: **Java 17 · Maven · MySQL 8.0.19+ (InnoDB, `utf8mb4`) · JDBC · Servlet 4.0 (`javax.servlet`) / JSP · Tomcat 9**

Authoritative DDL and reference scripts:
- [schema.sql](file:///c:/Users/puru/Desktop/Wall-Street-Challenge/schema.sql)
- [seed.sql](file:///c:/Users/puru/Desktop/Wall-Street-Challenge/seed.sql)
- [db/privileges.sql](file:///c:/Users/puru/Desktop/Wall-Street-Challenge/db/privileges.sql)
- [src/test/sql/validate_database.sql](file:///c:/Users/puru/Desktop/Wall-Street-Challenge/src/test/sql/validate_database.sql)

---

## 1. Database Architecture Overview

- **Storage engine & types:** InnoDB with `utf8mb4` / `utf8mb4_0900_ai_ci`. Surrogate primary keys use `BIGINT UNSIGNED` (or `SMALLINT`/`TINYINT UNSIGNED` for small lookup tables). Monetary values use `DECIMAL(20,4)`, prices use `DECIMAL(18,4)`, quantities use `DECIMAL(20,6)`, percentages/ratios use `DECIMAL(12,6)`, and timestamps use UTC `DATETIME(3)`. Never use `FLOAT` or `DOUBLE`.
- **MVP scope & limitation:** The seeded market universe is an **India-focused MVP**, consisting of **50 tradable INR instruments on NSE** (40 equities + 10 ETFs) and **2 non-tradable Indian benchmark indices** (`NIFTY50` on `NSE`, `SENSEX` on `BSE`). Foreign exchanges (`NYSE`, `NASDAQ`, `LSE`) and foreign currencies (`USD`, `EUR`, `GBP`, `is_active = 0`) are reference placeholders only—this is **not** a globally diversified market in the MVP.
- **Core separation:**
  - `price_history` stores verified historical OHLCV bars only.
  - `price_path` + `price_path_bar` store deterministic synthetic future bars (`WORLD` for careers, `PRACTICE` for isolated practice sandboxes).
  - `simulation` tracks each user's clock (`sim_date`) and status (`ACTIVE`, `PAUSED`, `COMPLETED`, `RESET`).
  - `trading_account` unifies `CAREER`, `PRACTICE`, and `AI` accounts so `wallet`, `wallet_ledger`, `trade_order`, `trade`, `holding`, and `portfolio_snapshot` follow identical accounting rules.
- **Append-only vs mutable state:** `wallet_ledger`, `trade`, `portfolio_snapshot`, `season_result`, `xp_event`, `ai_decision_log`, and `audit_log` are append-only. `wallet` and `holding` are lock-protected caches that must reconcile to `wallet_ledger` and `trade`. Financial tables use `RESTRICT` on foreign keys; nothing in the money path is deleted.

---

## 2. Ownership and Relationship Rules

Every career, simulation, and player trading account must belong to the same `app_user`:

1. **Database-enforced composite foreign keys:**
   - `simulation` exposes `UNIQUE KEY uq_sim_id_user (id, user_id)`.
   - `trading_account` exposes `UNIQUE KEY uq_account_owner_sim (id, account_type, user_id, simulation_id)` and enforces `CONSTRAINT fk_account_sim_user FOREIGN KEY (simulation_id, user_id) REFERENCES simulation (id, user_id)`.
     - For `CAREER` and `PRACTICE` accounts, `ck_account_owner` requires `user_id IS NOT NULL`, so InnoDB strictly enforces `trading_account.user_id = simulation.user_id`.
     - For `AI` accounts, `ck_account_owner` requires `user_id IS NULL`, so InnoDB skips the composite `(simulation_id, user_id)` check while `fk_account_sim` still enforces `simulation_id`.
   - `career` enforces:
     - `fk_career_sim_user (simulation_id, user_id) REFERENCES simulation (id, user_id)` — career owner must equal simulation owner.
     - `fk_career_account_owner (trading_account_id, account_type, user_id, simulation_id) REFERENCES trading_account (id, account_type, user_id, simulation_id)` + `ck_career_type (account_type = 'CAREER')` — career owner and simulation must equal the trading account's owner, type (`CAREER`), and simulation.
   - `trade` enforces `fk_trade_order_consistency (order_id, trading_account_id, instrument_id, side) REFERENCES trade_order (id, trading_account_id, instrument_id, side)` so a trade fill can never attach to another account's order.
2. **Schema limitation & service-layer enforcement:**
   - `simulation.kind` is `ENUM('CAREER','PRACTICE')` while `trading_account.account_type` and `career.account_type` are `VARCHAR(10)`. MySQL InnoDB requires identical column types for foreign keys, so `simulation.kind` is not FK-linked to `account_type` without altering existing column types.
   - **Mitigation:** [CareerOwnershipService](file:///c:/Users/puru/Desktop/Wall-Street-Challenge/src/main/java/com/wsc/career/CareerOwnershipService.java) and [TradeExecutionService](file:///c:/Users/puru/Desktop/Wall-Street-Challenge/src/main/java/com/wsc/trading/TradeExecutionService.java) verify `simulation.kind = 'CAREER'` (or matching `CAREER`/`PRACTICE`) inside the same database transaction with `SELECT ... FOR UPDATE`, and never accept `trading_account_id` from client requests.

---

## 3. Wallet Accounting Conventions

- **Single source of truth for cash movements:** Every cash change to `wallet.available_balance` must be recorded in `wallet_ledger` inside the exact same JDBC transaction (`setAutoCommit(false)`).
- **One ledger entry per trade fill:**
  - `trade.net_cash_effect` stores the **complete signed cash movement including fees**.
  - `wallet_ledger` posts **exactly one** row per trade fill, with `amount = trade.net_cash_effect`:
    - `BUY`: `entry_type = 'TRADE_BUY'`, `amount = -(gross_amount + fee_amount)` (strictly `< 0`).
    - `SELL`: `entry_type = 'TRADE_SELL'`, `amount = +(gross_amount - fee_amount)` (normally `> 0`; net proceeds after fee).
  - Fee reporting is read from `trade.fee_amount` and `trade_order.fee_total`. **Do not** insert a second `FEE` row in `wallet_ledger` for trades, or cash would be deducted twice.
  - Database enforcement: `wallet_ledger` has `UNIQUE KEY uq_ledger_trade (wallet_id, trade_id)` (allowing unlimited `NULL` `trade_id` rows for non-trade events while forbidding >1 row per trade) and `ck_ledger_trade_entry` (`trade_id IS NULL OR entry_type IN ('TRADE_BUY','TRADE_SELL')`).
- **Signed entry conventions (`wallet_ledger.amount`):**
  - Positive (`> 0`): `INITIAL_FUNDING`, `FX_CREDIT`, `RELEASE`, and normal `TRADE_SELL` proceeds.
  - Negative (`< 0`): `TRADE_BUY`, `FX_DEBIT`, `RESERVE`, standalone non-trade `FEE`.
  - Non-zero (`<> 0`): `RESET`, `ADJUSTMENT`.
  - `balance_after` must always equal the wallet's `available_balance` after applying `amount`, and `balance_after >= 0` is enforced by `ck_ledger_balance`.
- **Transactional atomicity & lock order:**
  - Lock order in [TradeExecutionService](file:///c:/Users/puru/Desktop/Wall-Street-Challenge/src/main/java/com/wsc/trading/TradeExecutionService.java) and [TransactionManager](file:///c:/Users/puru/Desktop/Wall-Street-Challenge/src/main/java/com/wsc/common/tx/TransactionManager.java): `simulation` → `trading_account` → `wallet` → `holding`.
  - `trade_order`, `holding`, `wallet`, `trade`, and `wallet_ledger` are committed together or rolled back together on any failure.
- **Database privileges ([db/privileges.sql](file:///c:/Users/puru/Desktop/Wall-Street-Challenge/db/privileges.sql)):**
  - Runtime DB user (`wsc_app`) is granted `SELECT, INSERT` **only** (no `UPDATE`, no `DELETE`, no DDL) on `wallet_ledger`, `trade`, `portfolio_snapshot`, `season_result`, `xp_event`, `ai_decision_log`, and `audit_log`.
  - Reference tables are `SELECT`-only for `wsc_app`. Mutable operational tables (`wallet`, `holding`, `trade_order`, `simulation`, `career`, etc.) have `SELECT, INSERT, UPDATE` only (no `DELETE`).

---

## 4. Fee Calculation Conventions

Implemented in [MoneyMath](file:///c:/Users/puru/Desktop/Wall-Street-Challenge/src/main/java/com/wsc/common/money/MoneyMath.java) using `BigDecimal` (`RoundingMode.HALF_UP` to 2 decimal places, stored at scale 4):

- `execution_price`: `round2(close_price * (1 + slippage_bps / 10000))` for `BUY`; `round2(close_price * (1 - slippage_bps / 10000))` for `SELL` (`slippage_bps` default `0`).
- `gross_amount = round2(execution_price * quantity)`.
- `fee_amount = max(fee_min_amount, round2(gross_amount * fee_rate))` (defaults: `fee_rate = 0.0005`, `fee_min_amount = 1.00` INR). Identical for players and AI rivals.
- `net_cash_effect`:
  - `BUY`: `-(gross_amount + fee_amount)`
  - `SELL`: `+(gross_amount - fee_amount)`
  - Enforced in MySQL by `ck_trade_net_cash`.
- Cost basis & realized P/L (weighted average cost, no short selling):
  - `BUY`: `cost_basis_total += gross_amount + fee_amount` (buy fees capitalized).
  - `SELL`: `cost_removed = (sell_qty == held_qty) ? cost_basis_total : round4(cost_basis_total * sell_qty / held_qty)`; `realized_pnl = (gross_amount - fee_amount) - cost_removed`.

---

## 5. Portfolio Valuation and Currency Rules

- **Valuation currency (`portfolio_snapshot.valuation_currency`):**
  - `portfolio_snapshot` includes `valuation_currency CHAR(3) NOT NULL DEFAULT 'INR'` referencing `currency(code)` via `fk_psnap_ccy`.
  - `cash_balance`, `holdings_value`, `net_worth`, `realized_pnl`, and `unrealized_pnl` are all denominated in `valuation_currency` (`INR` in the MVP, matching `trading_account.base_currency`).
- **FX rate for foreign holdings:**
  - In the India-focused MVP, all 50 tradable instruments trade in `INR` on `NSE`, and foreign currencies (`USD`, `EUR`, `GBP`) are inactive (`is_active = 0`). Therefore, **no foreign holdings exist** and the effective FX rate is `1.0` (no FX conversion runs).
- **Whether the snapshot stores the FX conversion rate:**
  - `portfolio_snapshot` **does not** store a per-snapshot FX conversion rate column in the MVP to avoid premature multi-currency complexity.
  - When multi-currency instruments are enabled later, valuation will look up `fx_rate` for `(instrument.currency_code, valuation_currency, sim_date)` and a child/audit rate record can be added without breaking the MVP schema.

---

## 6. Season Progression and Ranking Rules

Implemented in [SeasonProgressionService](file:///c:/Users/puru/Desktop/Wall-Street-Challenge/src/main/java/com/wsc/season/SeasonProgressionService.java) and `season` / `season_participation` / `season_result`:

- **Provisional vs final rankings:**
  - While `season.status = 'ACTIVE'`, standings queried from `season_participation` are strictly **provisional** and never written as `GLOBAL` `season_result` rows.
  - Local `CAREER_LEAGUE` (player vs their 5 simulation-local AI rivals) finalizes when the simulation reaches/passes `season.end_date`.
  - `GLOBAL` rankings are calculated and locked into append-only `season_result` **only when an admin closes the season** (`season.status = 'CLOSED'`, recording `season.closed_at` and `season.closed_by`), and **only `FINALIZED` `CAREER` participations** enter `GLOBAL` rankings. `PRACTICE` accounts are structurally blocked by `fk_part_account_type` + `ck_part_type`.
- **Late-joining behaviour (`season_allow_late_join`, `season_min_days_for_global_rank`):**
  - If a career enters an `ACTIVE` season after `season.start_date`, its `joined_sim_date` is recorded and `start_net_worth` is frozen at its portfolio net worth on `joined_sim_date` (no retroactive credit for prior days).
  - Late joiners with fewer than `season_min_days_for_global_rank` (default `10`) trading days remaining between `joined_sim_date` and `season.end_date` are ineligible for `GLOBAL` final rankings (`SeasonProgressionService.isEligibleForGlobalFinalRanking`).
- **Preventing unfair clock advancement on a shared `WORLD` path:**
  - *Architectural issue:* In a pure per-user clock design over one deterministic `WORLD` `price_path`, a player could advance rapidly to `season.end_date` ahead of peers or use a second account to scout future `WORLD` prices.
  - *Smallest viable implementation (without removing single-player responsiveness):*
    1. Keep `simulation.sim_date` per user so players can catch up at their own pace without a background daemon.
    2. Gate `CAREER` advancement with `system_setting.world_horizon_date` (`SeasonProgressionService.ensureWithinWorldHorizon`). Players may advance freely up to `world_horizon_date`, but **cannot** advance past it (`PRACTICE` simulations on private paths remain unrestricted).
    3. In production/competitive seasons, advance `world_horizon_date` on a real-time cadence (e.g., 1–5 trading days per real day via admin or scheduled update) so no player can outrun the cohort or scout unreleased future bars. (If left blank in local single-player demo mode, the horizon cap is disabled and documented as demo-only.)

---

## 7. Historical-Data Requirements

Implemented in [HistoricalDataValidator](file:///c:/Users/puru/Desktop/Wall-Street-Challenge/src/main/java/com/wsc/ingestion/HistoricalDataValidator.java) and `price_history`:

- **Minimum session threshold (`min_historical_bars = 260`):**
  - AI strategy lookbacks: Value (`252`-day high), Quant (`60`-day lookback), Momentum (`20`/`50`-day MAs).
  - World-path initialization and full 5-strategy AI enablement require **at least 260 valid daily trading sessions per active instrument** (not 260 calendar days, because weekends and market holidays reduce trading days per year).
- **Validation rules enforced on CSV import & DB:**
  1. **Valid instrument symbols:** Symbol + exchange must match an active seeded `instrument` (`NSE` equities/ETFs, `NSE` `NIFTY50`, `BSE` `SENSEX`).
  2. **Valid dates:** Parseable ISO `YYYY-MM-DD` date, not after the configured historical cutoff date.
  3. **Chronological ordering:** Strictly increasing `price_date` per instrument within an import batch.
  4. **Duplicate `(instrument, date)`:** Rejected both in-batch and by `UNIQUE KEY uq_price_history (instrument_id, price_date)`.
  5. **OHLC consistency:** `low_price > 0`, `low_price <= high_price`, `low_price <= open_price <= high_price`, `low_price <= close_price <= high_price`, `adj_close_price IS NULL OR adj_close_price > 0` (enforced both in Java and MySQL `CHECK`s).
  6. **Non-negative volume:** `volume >= 0` (`BIGINT UNSIGNED` + Java check).
  7. **Missing trading sessions:** Weekday gaps `> 5` sessions emit explicit validation warnings without filling gaps.
  8. **Insufficient historical records:** Any instrument with `< 260` valid trading sessions blocks world-path creation.
- **No fabrication:** Missing historical bars are **never** interpolated, forward-filled, or synthesized into `price_history`.

---

## 8. Data Provenance Conventions

- `MANUAL`: Reserved for reference tables and manually curated instrument metadata inserted via `seed.sql` or admin entry (all 50 tradable instruments + 2 reference indices in `seed.sql` use `MANUAL`).
- `CSV_IMPORT`: Reserved strictly for real historical market OHLCV data imported via CSV (`import_batch` + `price_history`), recording the file origin in `import_batch.file_name`.
- `SYNTHETIC` (`SIM_GENERATED`): Reserved strictly for simulated future bars generated into `price_path_bar` and synthetic `market_event` rows. Synthetic bars must never be written to `price_history` and must always be labelled as simulated/synthetic in API responses and UI.

---

## 9. Admin Bootstrap Procedure

Implemented in [AdminBootstrap](file:///c:/Users/puru/Desktop/Wall-Street-Challenge/src/main/java/com/wsc/bootstrap/AdminBootstrap.java) and [PasswordHasher](file:///c:/Users/puru/Desktop/Wall-Street-Challenge/src/main/java/com/wsc/security/PasswordHasher.java):

- **No seeded credentials:** `seed.sql` never inserts `app_user` rows or passwords (plaintext or hashed).
- **One-time environment-driven creation:**
  - Reads `WSC_ADMIN_USERNAME` (default `admin`), `WSC_ADMIN_EMAIL`, and `WSC_ADMIN_PASSWORD` from environment variables.
  - Validates password length (`8–72` UTF-8 bytes) and hashes with BCrypt (cost `12`) before touching the database.
  - Runs inside a transaction locking `app_user` rows with `role.code = 'ADMIN' ... FOR UPDATE`: if an `ADMIN` already exists, exits with `ALREADY_EXISTS` and creates no duplicate.
  - Creates `app_user`, `investor_profile`, `user_preference`, and an `audit_log` (`ADMIN_BOOTSTRAP`) entry atomically.
  - Never logs plaintext passwords or hashes.
- **Git exclusion:** [.gitignore](file:///c:/Users/puru/Desktop/Wall-Street-Challenge/.gitignore) excludes `.env`, `.env.*` (except [.env.example](file:///c:/Users/puru/Desktop/Wall-Street-Challenge/.env.example)), `*.local`, `secrets/`, `config.local.properties`, and logs.

---

## 10. Database Setup and Testing Instructions

### Target Database Selection & Isolation

- **Development database (`wsc`)** and **test database (`wsc_test`)** must remain strictly isolated.
- `schema.sql`, `seed.sql`, and `src/test/sql/validate_database.sql` do **not** hardcode `USE wsc;`; the target database is selected explicitly either via the `mysql` CLI database argument (`mysql -u root -p <db_name> < schema.sql`) or via the helper entrypoints [db/init_dev.sql](file:///c:/Users/puru/Desktop/Wall-Street-Challenge/db/init_dev.sql) and [db/init_test.sql](file:///c:/Users/puru/Desktop/Wall-Street-Challenge/db/init_test.sql).
- Running `schema.sql` or `seed.sql` without selecting a database fails safely with `ERROR 1046 (3D000): No database selected`.
- `src/test/sql/validate_database.sql` asserts `DATABASE() <> 'wsc'` and refuses to run against the development schema.
- [DatabaseConfig](file:///c:/Users/puru/Desktop/Wall-Street-Challenge/src/main/java/com/wsc/config/DatabaseConfig.java) enforces the same separation in Java:
  - `loadDevelopment()` reads `WSC_DB_URL`, `WSC_DB_USER`, `WSC_DB_PASSWORD`.
  - `loadTest()` / `loadTestIfConfigured()` reads `WSC_TEST_DB_URL`, `WSC_TEST_DB_USER`, `WSC_TEST_DB_PASSWORD`, rejects URLs targeting `wsc` or MySQL system schemas (`mysql`, `sys`, `information_schema`, `performance_schema`), and **never** falls back to `WSC_DB_*` or `root`.

### Fresh MySQL 8.0.19+ Development Setup (`wsc`)

Run from the repository root:

```bash
# 1. Create schema and seed reference data into development database 'wsc'
mysql -u root -p < db/init_dev.sql
```

### Safe Account Provisioning (`wsc_app` and `wsc_test_user`)

Account creation must be performed manually by an authenticated DBA (`root`) with strong, locally supplied passwords (never commit passwords or use placeholder strings as real credentials):

1. **Check whether either account already exists** before creating or modifying anything:
   ```sql
   SELECT user, host FROM mysql.user WHERE user IN ('wsc_app', 'wsc_test_user');
   ```
   If an account already exists, inspect its current privileges and stop for review—do **not** blindly `REVOKE` or overwrite its password/grants:
   ```sql
   SHOW GRANTS FOR 'wsc_app'@'localhost';
   SHOW GRANTS FOR 'wsc_test_user'@'localhost';
   ```
2. **If `'wsc_app'@'localhost'` does not exist**, create it interactively in `mysql -u root -p` using a strong locally supplied password, then apply the `wsc.*` `GRANT` statements from [db/privileges.sql](file:///c:/Users/puru/Desktop/Wall-Street-Challenge/db/privileges.sql) (note: review lines 9–13 of `db/privileges.sql` first and skip its `CREATE USER`/`REVOKE` header if you created the user interactively):
   ```sql
   CREATE USER 'wsc_app'@'localhost' IDENTIFIED BY '<enter-strong-unique-app-password>';
   ```
3. **If `'wsc_test_user'@'localhost'` does not exist**, create it interactively in `mysql -u root -p` using a separate strong locally supplied password, then apply [db/privileges_test.sql](file:///c:/Users/puru/Desktop/Wall-Street-Challenge/db/privileges_test.sql):
   ```sql
   CREATE USER 'wsc_test_user'@'localhost' IDENTIFIED BY '<enter-strong-unique-test-password>';
   ```
   ```bash
   mysql -u root -p < db/privileges_test.sql
   ```
4. **Strict isolation requirement:** `'wsc_test_user'@'localhost'` must have **zero** privileges on `wsc` (its grants in `db/privileges_test.sql` target `wsc_test` exclusively).

### Isolated Test Database Setup & SQL Validation (`wsc_test`)

Run from the repository root:

```bash
# 1. Initialize isolated test database 'wsc_test'
mysql -u root -p < db/init_test.sql

# 2. Run SQL constraint & accounting validation against 'wsc_test' (never 'wsc')
mysql -u root -p wsc_test < src/test/sql/validate_database.sql
```

> **Important:** Both `validate_database.sql` and `DatabaseValidationIT` persist test fixtures inside `wsc_test` across runs. Re-initializing `wsc_test` (`DROP DATABASE` followed by `db/init_test.sql`) is an **explicit, intentional destructive operation**—only perform it when you deliberately want to wipe `wsc_test` and re-seed from scratch.

### Run One-Time Admin Bootstrap

```powershell
# PowerShell: supply credentials via environment variables (never commit .env or real passwords)
$env:WSC_DB_URL = "jdbc:mysql://localhost:3306/wsc?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC"
$env:WSC_DB_USER = "wsc_app"
$env:WSC_DB_PASSWORD = "<strong-app-db-password>"
$env:WSC_ADMIN_USERNAME = "admin"
$env:WSC_ADMIN_EMAIL = "admin@example.com"
$env:WSC_ADMIN_PASSWORD = "<strong-admin-password>"

.\mvnw.cmd -q compile exec:java -Dexec.mainClass="com.wsc.bootstrap.AdminBootstrap"
```

### Run Maven Unit & Integration Tests

```powershell
# Unit tests only (no DB required; skips DatabaseValidationIT when WSC_TEST_DB_* are unset)
.\mvnw.cmd clean test

# Live MySQL 8 integration tests against isolated 'wsc_test' using a dedicated test user (never root)
$env:WSC_TEST_DB_URL = "jdbc:mysql://localhost:3306/wsc_test?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC"
$env:WSC_TEST_DB_USER = "wsc_test_user"
$env:WSC_TEST_DB_PASSWORD = "<strong-test-db-password>"
.\mvnw.cmd verify
```

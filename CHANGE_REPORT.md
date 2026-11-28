# Database Correction & Validation Change Report

## 1. Modified Tables, Columns, Constraints, and Indexes (`schema.sql`)

| Table | Change Type | Details |
| --- | --- | --- |
| `price_history` | Constraint added | Added `ck_ph_adj_pos` (`CHECK (adj_close_price IS NULL OR adj_close_price > 0)`). |
| `simulation` | Index added | Added `UNIQUE KEY uq_sim_id_user (id, user_id)` as target for ownership composite FKs. |
| `trading_account` | Indexes & FK added | Added `UNIQUE KEY uq_account_owner_sim (id, account_type, user_id, simulation_id)`, `KEY ix_account_sim_user (simulation_id, user_id)`, and `CONSTRAINT fk_account_sim_user FOREIGN KEY (simulation_id, user_id) REFERENCES simulation (id, user_id)`. |
| `career` | Indexes & FKs added | Added `KEY ix_career_sim_user`, `KEY ix_career_acct_owner`, `CONSTRAINT fk_career_sim_user FOREIGN KEY (simulation_id, user_id) REFERENCES simulation (id, user_id)`, and replaced `fk_career_account_type` with `CONSTRAINT fk_career_account_owner FOREIGN KEY (trading_account_id, account_type, user_id, simulation_id) REFERENCES trading_account (id, account_type, user_id, simulation_id)`. |
| `trade_order` | Index added | Added `UNIQUE KEY uq_order_trade_consistency (id, trading_account_id, instrument_id, side)`. |
| `trade` | Index, FK & CHECKs modified/added | Replaced `fk_trade_order` with `fk_trade_order_consistency (order_id, trading_account_id, instrument_id, side) REFERENCES trade_order (...)`, added `KEY ix_trade_order_consistency`, `ck_trade_gross (gross_amount > 0)`, and `ck_trade_net_cash` (`BUY = -(gross+fee)`, `SELL = +(gross-fee)`). |
| `wallet_ledger` | Unique key & CHECKs modified/added | Replaced `UNIQUE KEY uq_ledger_trade_entry (wallet_id, trade_id, entry_type)` with `UNIQUE KEY uq_ledger_trade (wallet_id, trade_id)` to enforce at most one ledger entry per trade; added `ck_ledger_trade_entry`, `ck_ledger_buy_sign`, `ck_ledger_funding_sign`, and `ck_ledger_fx_sign`. |
| `portfolio_snapshot` | Column, index & FK added | Added `valuation_currency CHAR(3) NOT NULL DEFAULT 'INR'`, `KEY ix_psnap_ccy`, and `CONSTRAINT fk_psnap_ccy FOREIGN KEY (valuation_currency) REFERENCES currency (code)`. |
| `season` | Columns, index & FK added | Added `closed_at DATETIME(3) NULL`, `closed_by BIGINT UNSIGNED NULL`, `KEY ix_season_closed_by`, and `CONSTRAINT fk_season_closed_by FOREIGN KEY (closed_by) REFERENCES app_user (id)`. |
| `season_participation` | Columns added | Added `joined_sim_date DATE NULL` and `finalized_sim_date DATE NULL`. |

## 2. Modified Seed Records (`seed.sql`)

- **`currency`**: Set `is_active = 1` for `INR` and `is_active = 0` for `USD`, `EUR`, `GBP` (MVP placeholder currencies).
- **`data_source`**: Clarified descriptions so `CSV_IMPORT` is strictly for historical OHLCV CSV files, `SIM_GENERATED` (`SYNTHETIC`) is for future `price_path_bar` only, and `MANUAL` is for reference rows and manually curated instrument metadata.
- **`instrument` (40 NSE equities + 10 NSE ETFs)**: Changed `data_source_id` lookup from `CSV_IMPORT` to `MANUAL`.
- **`instrument` (`SENSEX` & `NIFTY50`)**: Split reference index insertion so `SENSEX` maps to `BSE` (`ex.code = 'BSE'`) while `NIFTY50` remains on `NSE`, both with `data_source = 'MANUAL'`.
- **`benchmark`**: Updated `NIFTY50` and `SENSEX` lookups to join `exchange` (`NSE` / `BSE`) explicitly.
- **`system_setting`**: Added `default_valuation_currency` (`INR`), `min_historical_bars` (`260`), `season_min_days_for_global_rank` (`10`), `season_allow_late_join` (`true`), and `world_horizon_date` (`''`).

## 3. New Implementation, Privilege, Config, and Test Files

- [db/privileges.sql](file:///c:/Users/puru/Desktop/Wall-Street-Challenge/db/privileges.sql) — Least-privilege `wsc_app` grants (`SELECT, INSERT` only on append-only tables including `wallet_ledger` and `trade`).
- [.gitignore](file:///c:/Users/puru/Desktop/Wall-Street-Challenge/.gitignore) and [.env.example](file:///c:/Users/puru/Desktop/Wall-Street-Challenge/.env.example) — Secret exclusion and template.
- [pom.xml](file:///c:/Users/puru/Desktop/Wall-Street-Challenge/pom.xml) & [src/main/webapp/WEB-INF/web.xml](file:///c:/Users/puru/Desktop/Wall-Street-Challenge/src/main/webapp/WEB-INF/web.xml) — Java 17 / Tomcat 9 (`javax.servlet` 4.0) WAR build with Surefire, Failsafe (`*IT`), and WAR plugins.
- Java implementation:
  - [MoneyMath.java](file:///c:/Users/puru/Desktop/Wall-Street-Challenge/src/main/java/com/wsc/common/money/MoneyMath.java)
  - [TransactionManager.java](file:///c:/Users/puru/Desktop/Wall-Street-Challenge/src/main/java/com/wsc/common/tx/TransactionManager.java)
  - [PasswordHasher.java](file:///c:/Users/puru/Desktop/Wall-Street-Challenge/src/main/java/com/wsc/security/PasswordHasher.java)
  - [AdminBootstrap.java](file:///c:/Users/puru/Desktop/Wall-Street-Challenge/src/main/java/com/wsc/bootstrap/AdminBootstrap.java)
  - [CareerOwnershipService.java](file:///c:/Users/puru/Desktop/Wall-Street-Challenge/src/main/java/com/wsc/career/CareerOwnershipService.java)
  - [TradeExecutionService.java](file:///c:/Users/puru/Desktop/Wall-Street-Challenge/src/main/java/com/wsc/trading/TradeExecutionService.java)
  - [HistoricalDataValidator.java](file:///c:/Users/puru/Desktop/Wall-Street-Challenge/src/main/java/com/wsc/ingestion/HistoricalDataValidator.java)
  - [SeasonProgressionService.java](file:///c:/Users/puru/Desktop/Wall-Street-Challenge/src/main/java/com/wsc/season/SeasonProgressionService.java)
- Validation & tests:
  - [src/test/sql/validate_database.sql](file:///c:/Users/puru/Desktop/Wall-Street-Challenge/src/test/sql/validate_database.sql)
  - [MoneyMathTest.java](file:///c:/Users/puru/Desktop/Wall-Street-Challenge/src/test/java/com/wsc/common/money/MoneyMathTest.java)
  - [HistoricalDataValidatorTest.java](file:///c:/Users/puru/Desktop/Wall-Street-Challenge/src/test/java/com/wsc/ingestion/HistoricalDataValidatorTest.java)
  - [SeasonProgressionServiceTest.java](file:///c:/Users/puru/Desktop/Wall-Street-Challenge/src/test/java/com/wsc/season/SeasonProgressionServiceTest.java)
  - [AdminBootstrapTest.java](file:///c:/Users/puru/Desktop/Wall-Street-Challenge/src/test/java/com/wsc/bootstrap/AdminBootstrapTest.java)
  - [DatabaseValidationIT.java](file:///c:/Users/puru/Desktop/Wall-Street-Challenge/src/test/java/com/wsc/db/DatabaseValidationIT.java)
- Documentation:
  - [DATABASE_RULES.md](file:///c:/Users/puru/Desktop/Wall-Street-Challenge/DATABASE_RULES.md)

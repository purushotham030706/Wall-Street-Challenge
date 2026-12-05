# Wall Street Challenge 2.0 — Repository Audit & Gap Analysis

**Audit Date:** 2026-12-05  
**Base Consolidated Branch:** `feat/workstation-charts-ui` (`349bd9a`)  
**Active Build Branch:** `feat/wsc-2.0`

---

## 1. Git Branch Audit

| Branch | Head Commit | Relationship | Summary |
|---|---|---|---|
| `main` | `5a294e2` | Ancestor | Initial 42-table MySQL schema, seed, core services, and database rules |
| `chore/environment-setup` | `c9c38c9` | Ancestor of `feat/app-foundation` | Maven wrapper, `DatabaseConfig`, `DatabaseValidationIT` isolation |
| `feat/app-foundation` | `cce1c03` | Ancestor of `feat/phase2a-authentication` | HikariCP pool, `AppContextListener`, `AppServices` |
| `feat/phase2a-authentication` | `b693153` | Ancestor of `feat/mvp-playable-app` | BCrypt auth, `LoginServlet`, `RegisterServlet`, `AuthFilter`, `CsrfFilter` |
| `feat/mvp-playable-app` | `897f557` | Ancestor of `feat/workstation-charts-ui` | Career creation, `TradeExecutionService`, `PortfolioService`, Tomcat 9 scripts |
| `feat/workstation-charts-ui` | `349bd9a` | **Most complete baseline** | 174 Indian instruments, TradingView charts, SMA/EMA, Live Sim, Yahoo Finance loader, `README.md`, DOCX report |

**Consolidation finding:** `feat/workstation-charts-ui` (`349bd9a`) is a strict linear descendant of every other branch with zero unmerged work left behind on any other branch.

---

## 2. Existing Working Functionality

- **Foundation & Security:** Java 17, Tomcat 9 (`javax.servlet` 4.0.1), HikariCP 5.1.0, `TransactionManager`, BCrypt (cost 12), session rotation, `AuthFilter`, `CsrfFilter`, `SecurityHeadersFilter`.
- **Indian Market Universe:** 174 active NSE/BSE equities, ETFs, and 5 indices (`NIFTY50`, `SENSEX`, `NIFTYBANK`, `NIFTYIT`, `NIFTYMID100`) via `seed.sql` + `db/seed_expand_universe.sql`.
- **Charting & Simulation:** `/app/api/chart-data` (`SMA 20`, `SMA 50`, `EMA 20`), TradingView Lightweight Charts 4.2.1, `/app/api/sim-tick` (`Live Sim`), `scripts/load_real_nse_history.py` (Yahoo Finance loader), 260-day simulated fallback.
- **Trading & Portfolio:** Atomic `BUY`/`SELL` market orders (`TradeExecutionService`), `wallet_ledger`, `holding` weighted-average cost & realized P&L, `PortfolioService` (Net Worth, Daily P&L, Allocation, `portfolio_snapshot`), `/app/orders`, `/app/history`, `/app/achievements`.

---

## 3. Identified Gaps for Wall Street Challenge 2.0

| Area | Current State | Required for 2.0 |
|---|---|---|
| **Public Landing Page (`/`)** | `index.jsp` immediately redirects to `/login` | Full institutional landing page with Hero, Indian/Global market cards, live DB-backed market preview & compact chart, features, how-it-works, leaderboard preview, and footer |
| **Indian Market Route & UX** | `/app/market` only (auth-gated) | Public preview `/markets/india` + authenticated workstation `/app/market/india` (preserving `/app/market` alias), sector performance, and enhanced explorer |
| **Global Market Infrastructure** | `currency` has `USD`/`EUR`/`GBP` inactive; `exchange` has `NYSE`/`NASDAQ`/`LSE` with 0 instruments; no `fx_rate` rows | Activate `USD`, `GBP`, `EUR`, `JPY`, `HKD`; add `TSE`, `HKEX`; seed validated global equities/ETFs/indices; seed `fx_rate` pairs; implement `FxService` & timezone/session awareness |
| **Multi-Currency Trading** | `TradeExecutionService` assumes `INR` wallet only | Support FX conversion (`fx_conversion`, `FX_DEBIT`/`FX_CREDIT` in `wallet_ledger`) or multi-currency wallets under `trading_account`, currency-aware order ticket & portfolio valuation in base `INR` |
| **AI Trading Competitors** | `ai_persona` (5 personas) and `ai_decision_log` exist in `schema.sql` but no Java engine runs them | Modular `AiStrategy` interface (Momentum, Mean-Reversion, Trend-Following, Risk-Aware/Value), `AiCompetitorService` running on simulated day advancement without future-data leakage, logging to `ai_decision_log` and trading through `TradeExecutionService` |
| **Competitive Seasons & Leaderboard** | `SeasonProgressionService` has static rules only; no `season` rows or UI | Active season management, player + AI `season_participation`, dynamic ranking (`NET_WORTH`, `RETURN`, `RISK_ADJUSTED`), `/leaderboard` (public) and `/app/seasons` (authenticated) |
| **Portfolio Risk & Analytics** | Basic Net Worth, Daily/Unrealized/Realized P&L, allocation | Add Max Drawdown, Volatility, Sharpe Ratio (with documented assumptions), Currency Exposure, Sector Allocation, and Benchmark comparison (`NIFTY50` / `S&P 500`) |
| **User Market Preference** | `user_preference` has theme/locale/timezone only | Persist preferred default market (`INDIA` / `GLOBAL`) via `user_preference` or session + profile |
| **Documentation** | `README.md`, `DATABASE_RULES.md`, `CHANGE_REPORT.md` exist | Add `PROJECT_GAP_ANALYSIS.md`, `ARCHITECTURE.md`, `MARKET_DATA.md`, `GLOBAL_MARKET_SUPPORT.md`, `AI_STRATEGIES.md`, `TESTING.md` and update `README.md` / `CHANGE_REPORT.md` |

---

## 4. Database Strategy

Preserve all 42 tables in `schema.sql` and keep `seed.sql` untouched so `DatabaseValidationIT` continues to pass. Add:
1. `db/migration_wsc_2_0.sql` — idempotent forward migration adding `preferred_market` on `user_preference` (if absent) and `market_calendar` / exchange session metadata if needed.
2. `db/seed_global_markets.sql` — idempotent seed activating `USD`, `GBP`, `EUR`, `JPY`, `HKD`; adding `TSE` & `HKEX`; seeding real global equities/ETFs/indices across `NASDAQ`, `NYSE`, `LSE`, `TSE`, `HKEX`; seeding `fx_rate` pairs (`USD/INR`, `GBP/INR`, `EUR/INR`, `JPY/INR`, `HKD/INR`); and seeding an active `season`.

---

## 5. Testing Requirements

- Trading unit tests (BUY, SELL, insufficient cash/holdings, invalid qty, idempotency, rollback).
- Multi-currency FX conversion & precision tests (`INR <-> USD/GBP/EUR/JPY/HKD`, rounding, missing rate).
- AI strategy unit tests (Momentum, Mean-Reversion, Trend-Following, Value/Defensive, no future-data leakage, risk constraints).
- Season & leaderboard tests (participation, ranking, anti-manipulation).
- Market data & servlet tests (public landing, `/markets/india`, `/markets/global`, `/leaderboard`, `/app/api/chart-data`, `/app/api/sim-tick`, `/app/seasons`).

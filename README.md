# Wall Street Challenge

A Java and J2EE stock market simulation and institutional-style trading workstation built with **Java 17**, **Apache Tomcat 9**, **Servlets (`javax.servlet` 4.0.1)**, **JSP/JSTL**, **JDBC**, **HikariCP**, and **MySQL 8**.

> **Note:** Market progression in the trading engine uses simulated session data (`SIMULATED MARKET DATA`), with optional historical NSE/BSE daily OHLCV ingestion from Yahoo Finance.

---

## Key Features

- **Authentication & Session Security:** User registration and login with **BCrypt** (cost 12) password hashing, session rotation on login, `AuthFilter` route protection (`/app/*`), and `CsrfFilter` token validation (`_csrf` / `X-CSRF-Token`).
- **Isolated Career Trading:** Initialize a `CAREER` simulation workspace with **₹10,00,000.00** virtual starting capital and a dedicated double-entry `wallet_ledger`.
- **Public Institutional Landing Page & Explorers:** Dedicated landing page (`/home` / `/`), public Indian Market Explorer (`/markets/india`), public Global Market Explorer (`/markets/global`), and live public Season Leaderboard (`/leaderboard`).
- **Expanded Indian & Global Market Universe:**
  - **India Desk (`/app/market/india`):** 174 NSE/BSE equities, ETFs, and 5 indices (`NIFTY50`, `SENSEX`, `NIFTYBANK`, `NIFTYIT`, `NIFTYMID100`) in `INR`.
  - **Global Desk (`/app/market/global`):** International equities, ETFs, and indices across `NASDAQ`, `NYSE` (`USD`), `LSE` (`GBP`), `TSE` (`JPY`), and `HKEX` (`HKD`) with live exchange timezone/session status and `BigDecimal` FX conversion (`FxService` + `fx_conversion` audit log).
- **Interactive Candlestick Charting:** Powered by **TradingView Lightweight Charts (v4.2.1)** with `/app/api/chart-data` and `/api/public-chart-data`, timeframe slicing (`1D`, `1W`, `1M`, `3M`, `6M`, `1Y`, `ALL`), crosshair OHLCV readout, volume histogram, and server-computed **SMA 20**, **SMA 50**, and **EMA 20** overlays.
- **Algorithmic AI Competitors & Seasons (`/app/seasons`):** 5 AI rivals (`Momentum`, `Mean-Reversion`, `Trend-Following`, `Value/Defensive`) evaluating market closes up to `sim_date` (zero future leakage), executing orders through `TradeExecutionService`, and logging decisions to `ai_decision_log`.
- **Portfolio Risk & Analytics (`/app/portfolio`):** Total Net Worth, Daily P&L, Unrealized/Realized P&L, Max Drawdown, Annualized Volatility, Sharpe Ratio (documented 6.5% Rf assumption), Sector & Currency Exposure, Order Blotter (`/app/orders`), Trade History (`/app/history`), and Achievements (`/app/achievements`).

---

## Technology Stack

| Layer | Technologies |
|---|---|
| **Backend** | Java 17, `javax.servlet` 4.0.1, Apache Tomcat 9, HikariCP 5.1.0, Jackson Databind 2.17.2, jBCrypt 0.4 |
| **Frontend** | JSP 2.3, JSTL 1.2, HTML5, CSS3, Vanilla ES6 JavaScript, TradingView Lightweight Charts 4.2.1 |
| **Database** | MySQL 8 (42-table relational schema), JDBC (`mysql-connector-j` 8.4.0) |
| **Build & Test** | Apache Maven (`mvnw.cmd`), JUnit 5.10.2 (Surefire & Failsafe), `maven-war-plugin` |
| **Data Loader** | Python 3 (`yfinance`, `mysql-connector-python`) |

---

## Local Setup & Run (Windows / PowerShell)

### 1. Database Setup (MySQL 8)
Create the `wsc` schema, load the baseline seed, apply the expanded Indian market universe, and configure the `wsc_app` user:

```powershell
cmd /c "mysql -u root -p < schema.sql"
cmd /c "mysql -u root -p wsc < seed.sql"
cmd /c "mysql -u root -p wsc < db\seed_expand_universe.sql"
cmd /c "mysql -u root -p wsc < db\migration_wsc_2_0.sql"
cmd /c "mysql -u root -p wsc < db\seed_global_markets.sql"
cmd /c "mysql -u root -p < db\privileges.sql"
```

### 2. (Optional) Load Real NSE/BSE Historical OHLCV Data
```powershell
pip install yfinance mysql-connector-python
python scripts\load_real_nse_history.py
```

### 3. Build, Test & Launch on Tomcat 9
```powershell
$env:WSC_DB_PASSWORD = "<your_wsc_app_password>"
.\scripts\start-local.ps1
```

Open in your browser:
`http://localhost:8080/wall-street-challenge/` (or `/login` directly)

To stop Tomcat:
```powershell
.\scripts\stop-local.ps1
```

### 4. Run Maven Verification
```powershell
.\mvnw.cmd -B clean verify
```
*(Integration tests in `DatabaseValidationIT` run when `WSC_TEST_DB_*` environment variables are configured and are skipped otherwise.)*

---

## Project Structure

```text
├── LICENSE                     # Proprietary copyright notice (All Rights Reserved)
├── THIRD_PARTY_NOTICES.md      # Third-party dependency & market data licensing
├── schema.sql                  # 42-table MySQL 8 schema
├── seed.sql                    # Baseline 52 instruments, levels, personas, achievements
├── db/
│   ├── seed_expand_universe.sql# Expands Indian universe to 174 NSE/BSE instruments
│   ├── migration_wsc_2_0.sql   # Forward migration for WSC 2.0 preferences
│   ├── seed_global_markets.sql # Global exchanges, currencies, FX rates, Season 1
│   └── privileges.sql          # Least-privilege MySQL grants for wsc_app
├── scripts/
│   ├── start-local.ps1         # Builds WAR and starts local Apache Tomcat 9
│   ├── stop-local.ps1          # Stops local Apache Tomcat 9
│   └── load_real_nse_history.py# Yahoo Finance historical OHLCV loader (India & Global)
├── docs/
│   └── Wall_Street_Challenge_Project_Report.docx
├── ARCHITECTURE.md             # System layers & multi-currency design
├── GLOBAL_MARKET_SUPPORT.md    # Supported global exchanges & FX rules
├── AI_STRATEGIES.md            # Algorithmic AI competitor strategies
├── MARKET_DATA.md              # Data provenance & simulation rules
├── TESTING.md                  # Unit & integration test guide
└── src/
    ├── main/java/com/wsc/      # Auth, career, market, FX, AI, seasons, servlets/filters
    ├── main/webapp/            # JSP views, .jspf fragments, CSS, and JS
    └── test/java/com/wsc/      # JUnit 5 unit and Failsafe integration tests
```

---

## Copyright & Licensing

- **Original Application Code & Documentation:** Copyright © 2026 Purushotham M. All Rights Reserved. See [LICENSE](LICENSE) for proprietary terms and restrictions.
- **Third-Party Components & External Market Data:** Open-source dependencies (including `mysql-connector-j` under GPLv2 with Universal FOSS Exception, HikariCP, Jackson, jBCrypt, JSTL, SLF4J, JUnit 5, and TradingView Lightweight Charts) and external market data sources (Yahoo Finance) remain governed by their respective licenses and terms. See [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) for full details and compliance notes.

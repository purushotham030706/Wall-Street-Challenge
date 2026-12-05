# Architecture — Wall Street Challenge 2.0

## 1. Layered MVC Design

1. **Presentation Layer (`src/main/webapp/`):**
   - Public pages: `landing.jsp` (`/home`, forwarded from `index.jsp`), `public-market.jsp` (`/markets/india`, `/markets/global`), `public-leaderboard.jsp` (`/leaderboard`), `login.jsp`, `register.jsp`, and `fragments/public-nav.jspf`.
   - Authenticated workstation: `app-home.jsp`, `market.jsp` (`/app/market/india`, `/app/market/global`, `/app/market`), `portfolio.jsp`, `seasons.jsp`, `orders.jsp`, `history.jsp`, `achievements.jsp`, `fragments/app-nav.jspf`, `fragments/app-sidebar.jspf`.
   - Frontend assets: `css/wsc-terminal.css` (shared dark institutional design system) and `js/wsc-market.js` (TradingView Lightweight Charts 4.2.1, crosshair OHLCV, FX-aware order preview, Live Sim polling).

2. **Web / Controller & Security Filter Layer (`com.wsc.web`):**
   - Filter chain (`web.xml`): `SecurityHeadersFilter` -> `AuthFilter` (`/app/*`, `/login`, `/register`) -> `CsrfFilter` (`/*` on state-changing requests).
   - Lifecycle: `AppContextListener` initializes HikariCP + `AppServices` on startup and shuts down the pool on context destroy.

3. **Service Layer (`com.wsc.*`):**
   - `AuthService` (BCrypt cost 12, timing-equalized verification)
   - `CareerService` & `CareerOwnershipService` (isolated `CAREER` simulation with ₹10,00,000.00 base capital)
   - `DemoMarketService` & `MarketSessionService` (India/Global scoped quotes, exchange timezones, SMA 20/50 & EMA 20, deterministic day advancement)
   - `FxService` (`fx_rate` lookup & `BigDecimal` conversion)
   - `TradeExecutionService` (atomic `BUY`/`SELL` orders, `fx_conversion`, `wallet_ledger`)
   - `PortfolioService` (holdings valuation in `INR`, Daily/Unrealized/Realized P&L, Sector & Currency Exposure, Risk Metrics)
   - `AiCompetitorService` & `AiStrategies` (modular algorithmic rivals)
   - `SeasonLeaderboardService` & `SeasonProgressionService` (competitive seasons & rankings)

4. **Data-Access & Database Layer:**
   - `TransactionManager` wraps HikariCP JDBC connections (`autoCommit = false`).
   - MySQL 8 (`schema.sql`, 42 tables) with least-privilege `wsc_app` runtime grants.

## 2. Career & Multi-Currency Design Decision

Each user maintains a **single isolated `CAREER` `trading_account` with `base_currency = 'INR'` (₹10,00,000.00)** so all human players and AI competitors are compared on an identical capital basis in Competitive Seasons. International instruments trade in their native exchange currency (`USD`, `GBP`, `JPY`, `HKD`) and convert atomically to/from `INR` via `FxService` (`fx_rate` + `fx_conversion` audit log) at execution and mark-to-market valuation time.

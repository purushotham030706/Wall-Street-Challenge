# Testing & Verification — Wall Street Challenge 2.0

## Automated Test Suites (`.\mvnw.cmd -B clean verify`)

1. **Unit Tests (Maven Surefire):**
   - `AuthServiceTest`, `PasswordHasherTest`, `AdminBootstrapTest`, `AuthSecurityWebTest`
   - `MoneyMathTest`, `DatabaseConfigTest`, `HikariDataSourceFactoryTest`, `AppContextListenerTest`
   - `HistoricalDataValidatorTest`, `DemoMarketServiceTest`, `SeasonProgressionServiceTest`
   - `ChartDataServletTest`, `SimTickServletTest`
   - `FxServiceTest` (currency conversion precision & exchange session/timezone checks)
   - `AiStrategiesTest` (Momentum, Mean-Reversion, Value signals & insufficient-history guards)
   - `PortfolioRiskMetricsTest` (cumulative return, max drawdown, volatility, Sharpe ratio, empty-snapshot guard)

2. **Database Integration Tests (Maven Failsafe — `DatabaseValidationIT`):**
   - Runs against isolated `wsc_test` database when `WSC_TEST_DB_USER`, `WSC_TEST_DB_PASSWORD`, and `WSC_TEST_DB_NAME=wsc_test` are set.
   - Reports as `SKIPPED` when `WSC_TEST_DB_*` environment variables are unset.

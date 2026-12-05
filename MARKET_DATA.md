# Market Data Architecture — Wall Street Challenge 2.0

## Data Sources & Provenance

| Source | Storage Table | Usage | Labelling |
|---|---|---|---|
| **Yahoo Finance (`yfinance` via `scripts/load_real_nse_history.py`)** | `price_path_bar` | Listing-to-present daily split-adjusted OHLCV bars for Indian & Global instruments | Historical market data (non-live) |
| **Java Simulation Engine (`DemoMarketService`)** | `price_path_bar` | 260-day offline fallback + forward `Advance 1 Sim Day` / `Live Sim` bars | `SIMULATED MARKET DATA` |
| **FX Reference Rates (`db/seed_global_markets.sql` / `FxService`)** | `fx_rate` | `USD/INR`, `GBP/INR`, `EUR/INR`, `JPY/INR`, `HKD/INR` rates | `DB_FX_RATE` or `REFERENCE_FALLBACK` |

## Validation Rules

- `HistoricalDataValidator` and `scripts/load_real_nse_history.py` enforce `low_price > 0` and `low_price <= open_price, close_price <= high_price`.
- All simulated bars are strictly written to `price_path_bar` (never overwriting `price_history`).
- Forward `Live Sim` ticks (`/app/api/sim-tick`) use a deterministic pseudo-random walk seeded by `WORLD_SEED`, `instrument_id`, `bar_date`, and `symbol` in `BigDecimal`.

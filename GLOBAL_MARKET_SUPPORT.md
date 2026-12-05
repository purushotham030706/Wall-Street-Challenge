# Global Market Support — Wall Street Challenge 2.0

## Supported Exchanges & Currencies

| Market Scope | Exchange | Country | Currency | Timezone | Session Hours (Local) |
|---|---|---|---|---|---|
| `INDIA` | `NSE` | `IN` | `INR` (₹) | `Asia/Kolkata` | 09:15 – 15:30 |
| `INDIA` | `BSE` | `IN` | `INR` (₹) | `Asia/Kolkata` | 09:15 – 15:30 |
| `GLOBAL` | `NASDAQ` | `US` | `USD` ($) | `America/New_York` | 09:30 – 16:00 |
| `GLOBAL` | `NYSE` | `US` | `USD` ($) | `America/New_York` | 09:30 – 16:00 |
| `GLOBAL` | `LSE` | `GB` | `GBP` (£) | `Europe/London` | 08:00 – 16:30 |
| `GLOBAL` | `TSE` | `JP` | `JPY` (¥) | `Asia/Tokyo` | 09:00 – 15:00 |
| `GLOBAL` | `HKEX` | `HK` | `HKD` (HK$) | `Asia/Hong_Kong` | 09:30 – 16:00 |

## Multi-Currency Accounting Rules

1. Account base currency is `INR`.
2. Global instruments display prices in their native listing currency (`USD`, `GBP`, `JPY`, `HKD`).
3. On order execution (`TradeExecutionService`), `grossLocal = fillPrice * quantity` is converted via `FxService` (`fx_rate`) to `INR` (`grossBase`), fees are computed in `INR` (`max(₹1.00, grossBase * 0.0005)`), and an audit row is inserted into `fx_conversion`.
4. `holding.cost_basis_total`, `wallet.available_balance`, `wallet_ledger`, and `portfolio_snapshot` remain strictly in `INR` so currencies are never silently mixed.

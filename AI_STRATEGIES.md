# AI Trading Strategies — Wall Street Challenge 2.0

## Modular Engine (`com.wsc.ai`)

All AI competitors implement `AiStrategy` and operate under the **exact same simulation rules** as human players:
- Receive only `closesUpToSimDate` (`bar_date <= sim_date`) — **zero future-data leakage**.
- Execute trades through `TradeExecutionService.executeForAccountInConnection(...)` with standard brokerage fees and wallet/holding checks.
- Log every `BUY`, `SELL`, and `HOLD` decision with its computed mathematical rationale to `ai_decision_log`.

## Implemented Strategies

| Persona Code | Strategy Class | Logic & Signal |
|---|---|---|
| `MOMENTUM` | `MomentumStrategy` | 20/50-day SMA crossover (`SMA20 > SMA50` -> BUY; `SMA20 < SMA50` -> SELL) |
| `QUANT` | `MeanReversionStrategy` | 20-day z-score mean reversion (`z <= -1.25` -> BUY; `z >= 1.00` -> SELL) |
| `SCALPER` | `TrendFollowingStrategy` | 10-day high/low channel breakout (`close > 10d high` -> BUY; `close < 10d low` -> SELL) |
| `VALUE` / `DEFENSIVE` | `RiskAwareValueStrategy` | 90-day rolling-high discount (`>= 8%` discount -> BUY; `<= 1%` near high -> SELL) with conservative position sizing |

package com.wsc.ai;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * Concrete deterministic algorithmic strategies for AI trading competitors.
 */
public final class AiStrategies {

    private AiStrategies() {
    }

    public static AiStrategy forCode(String strategyCode) {
        if (strategyCode == null) {
            return new MomentumStrategy();
        }
        return switch (strategyCode.trim().toUpperCase()) {
            case "MOMENTUM" -> new MomentumStrategy();
            case "QUANT", "MEAN_REVERSION" -> new MeanReversionStrategy();
            case "SCALPER", "TREND" -> new TrendFollowingStrategy();
            case "VALUE", "DEFENSIVE" -> new RiskAwareValueStrategy();
            default -> new MomentumStrategy();
        };
    }

    static BigDecimal sma(List<BigDecimal> closes, int period) {
        if (closes.size() < period) {
            return null;
        }
        BigDecimal sum = BigDecimal.ZERO;
        for (int i = closes.size() - period; i < closes.size(); i++) {
            sum = sum.add(closes.get(i));
        }
        return sum.divide(BigDecimal.valueOf(period), 4, RoundingMode.HALF_UP);
    }

    static BigDecimal computeAffordableQty(AiStrategy.StrategyContext ctx) {
        if (ctx.currentPrice() == null || ctx.currentPrice().signum() <= 0 || ctx.fxRateToBase().signum() <= 0) {
            return BigDecimal.ZERO;
        }
        BigDecimal priceBase = ctx.currentPrice().multiply(ctx.fxRateToBase());
        BigDecimal budget = ctx.availableCash()
                .multiply(BigDecimal.valueOf(ctx.maxPositionPct()))
                .divide(BigDecimal.valueOf(100), 4, RoundingMode.DOWN);
        BigDecimal qty = budget.divide(priceBase, 0, RoundingMode.DOWN);
        if (qty.compareTo(BigDecimal.ONE) < 0) {
            return BigDecimal.ZERO;
        }
        return qty.min(BigDecimal.valueOf(50));
    }

    /**
     * 20/50-day SMA crossover momentum strategy.
     */
    public static final class MomentumStrategy implements AiStrategy {
        @Override
        public String strategyCode() {
            return "MOMENTUM";
        }

        @Override
        public StrategySignal evaluate(StrategyContext ctx) {
            List<BigDecimal> closes = ctx.closesUpToSimDate();
            if (closes.size() < 50) {
                return StrategySignal.hold("Insufficient history (<50 bars) for SMA 20/50 momentum");
            }
            BigDecimal sma20 = sma(closes, 20);
            BigDecimal sma50 = sma(closes, 50);
            if (sma20.compareTo(sma50) > 0 && ctx.heldQuantity().signum() == 0) {
                BigDecimal qty = computeAffordableQty(ctx);
                if (qty.signum() > 0) {
                    return new StrategySignal("BUY", qty,
                            "SMA20 (" + sma20.setScale(2, RoundingMode.HALF_UP) + ") > SMA50 (" + sma50.setScale(2, RoundingMode.HALF_UP) + ")");
                }
            } else if (sma20.compareTo(sma50) < 0 && ctx.heldQuantity().signum() > 0) {
                return new StrategySignal("SELL", ctx.heldQuantity().setScale(0, RoundingMode.DOWN),
                        "Momentum exit: SMA20 (" + sma20.setScale(2, RoundingMode.HALF_UP) + ") < SMA50");
            }
            return StrategySignal.hold("Momentum neutral on " + ctx.symbol());
        }
    }

    /**
     * 20-day z-score mean-reversion strategy.
     */
    public static final class MeanReversionStrategy implements AiStrategy {
        @Override
        public String strategyCode() {
            return "QUANT";
        }

        @Override
        public StrategySignal evaluate(StrategyContext ctx) {
            List<BigDecimal> closes = ctx.closesUpToSimDate();
            if (closes.size() < 20) {
                return StrategySignal.hold("Insufficient history (<20 bars) for z-score");
            }
            BigDecimal mean = sma(closes, 20);
            double sumSq = 0.0;
            for (int i = closes.size() - 20; i < closes.size(); i++) {
                double diff = closes.get(i).subtract(mean).doubleValue();
                sumSq += diff * diff;
            }
            double stdDev = Math.sqrt(sumSq / 20.0);
            if (stdDev <= 1e-6) {
                return StrategySignal.hold("Zero volatility on " + ctx.symbol());
            }
            double z = ctx.currentPrice().subtract(mean).doubleValue() / stdDev;
            if (z <= -1.25 && ctx.heldQuantity().signum() == 0) {
                BigDecimal qty = computeAffordableQty(ctx);
                if (qty.signum() > 0) {
                    return new StrategySignal("BUY", qty,
                            String.format("Oversold mean-reversion z=%.2f <= -1.25", z));
                }
            } else if (z >= 1.0 && ctx.heldQuantity().signum() > 0) {
                return new StrategySignal("SELL", ctx.heldQuantity().setScale(0, RoundingMode.DOWN),
                        String.format("Mean-reversion profit take z=%.2f >= 1.00", z));
            }
            return StrategySignal.hold(String.format("Z-score %.2f within neutral band", z));
        }
    }

    /**
     * 10-day trend-following breakout strategy.
     */
    public static final class TrendFollowingStrategy implements AiStrategy {
        @Override
        public String strategyCode() {
            return "SCALPER";
        }

        @Override
        public StrategySignal evaluate(StrategyContext ctx) {
            List<BigDecimal> closes = ctx.closesUpToSimDate();
            if (closes.size() < 11) {
                return StrategySignal.hold("Insufficient history (<11 bars) for breakout");
            }
            BigDecimal priorHigh = BigDecimal.ZERO;
            BigDecimal priorLow = closes.get(closes.size() - 11);
            for (int i = closes.size() - 11; i < closes.size() - 1; i++) {
                BigDecimal p = closes.get(i);
                if (p.compareTo(priorHigh) > 0) priorHigh = p;
                if (p.compareTo(priorLow) < 0) priorLow = p;
            }
            if (ctx.currentPrice().compareTo(priorHigh) > 0 && ctx.heldQuantity().signum() == 0) {
                BigDecimal qty = computeAffordableQty(ctx);
                if (qty.signum() > 0) {
                    return new StrategySignal("BUY", qty,
                            "10-day breakout above " + priorHigh.setScale(2, RoundingMode.HALF_UP));
                }
            } else if (ctx.currentPrice().compareTo(priorLow) < 0 && ctx.heldQuantity().signum() > 0) {
                return new StrategySignal("SELL", ctx.heldQuantity().setScale(0, RoundingMode.DOWN),
                        "10-day breakdown stop below " + priorLow.setScale(2, RoundingMode.HALF_UP));
            }
            return StrategySignal.hold("Price inside 10-day channel");
        }
    }

    /**
     * Risk-aware discount-to-high value/defensive strategy.
     */
    public static final class RiskAwareValueStrategy implements AiStrategy {
        @Override
        public String strategyCode() {
            return "VALUE";
        }

        @Override
        public StrategySignal evaluate(StrategyContext ctx) {
            List<BigDecimal> closes = ctx.closesUpToSimDate();
            if (closes.size() < 30) {
                return StrategySignal.hold("Insufficient history (<30 bars) for value anchor");
            }
            BigDecimal rollingHigh = BigDecimal.ZERO;
            for (int i = Math.max(0, closes.size() - 90); i < closes.size(); i++) {
                if (closes.get(i).compareTo(rollingHigh) > 0) {
                    rollingHigh = closes.get(i);
                }
            }
            if (rollingHigh.signum() <= 0) {
                return StrategySignal.hold("Invalid rolling high");
            }
            BigDecimal discountPct = rollingHigh.subtract(ctx.currentPrice())
                    .multiply(BigDecimal.valueOf(100))
                    .divide(rollingHigh, 2, RoundingMode.HALF_UP);
            if (discountPct.compareTo(new BigDecimal("8.00")) >= 0 && ctx.heldQuantity().signum() == 0) {
                BigDecimal qty = computeAffordableQty(ctx);
                if (qty.signum() > 0) {
                    return new StrategySignal("BUY", qty,
                            "Value discount " + discountPct + "% below 90-day high");
                }
            } else if (discountPct.compareTo(new BigDecimal("1.00")) <= 0 && ctx.heldQuantity().signum() > 0) {
                return new StrategySignal("SELL", ctx.heldQuantity().setScale(0, RoundingMode.DOWN),
                        "Value target reached near 90-day high");
            }
            return StrategySignal.hold("Discount " + discountPct + "% below high");
        }
    }
}

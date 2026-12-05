package com.wsc.ai;

import java.math.BigDecimal;
import java.util.List;

/**
 * Modular algorithmic trading strategy interface for AI competitors.
 * Strategies only receive historical closes up to the current simulation date (no future-data leakage).
 */
public interface AiStrategy {

    record StrategyContext(
            long instrumentId,
            String symbol,
            List<BigDecimal> closesUpToSimDate,
            BigDecimal currentPrice,
            BigDecimal heldQuantity,
            BigDecimal availableCash,
            BigDecimal fxRateToBase,
            int maxPositionPct) {
    }

    record StrategySignal(
            String decision,
            BigDecimal quantity,
            String rationale) {
        public static StrategySignal hold(String rationale) {
            return new StrategySignal("HOLD", BigDecimal.ZERO, rationale);
        }
    }

    String strategyCode();

    StrategySignal evaluate(StrategyContext ctx);
}

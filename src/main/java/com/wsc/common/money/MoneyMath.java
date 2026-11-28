package com.wsc.common.money;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * Deterministic BigDecimal financial calculations matching schema.sql DECIMAL scales.
 * Money columns use scale 4; prices and fees round HALF_UP to scale 2 and are stored at scale 4.
 */
public final class MoneyMath {

    public static final int MONEY_SCALE = 4;
    public static final int DISPLAY_SCALE = 2;
    private static final BigDecimal BPS_DIVISOR = new BigDecimal("10000");

    private MoneyMath() {
    }

    public static BigDecimal executionPrice(BigDecimal closePrice, String side, int slippageBps) {
        Objects.requireNonNull(closePrice, "closePrice");
        if (closePrice.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("closePrice must be > 0");
        }
        if (slippageBps < 0) {
            throw new IllegalArgumentException("slippageBps must be >= 0");
        }
        if (slippageBps == 0) {
            return scaleMoney(closePrice.setScale(DISPLAY_SCALE, RoundingMode.HALF_UP));
        }
        BigDecimal delta = BigDecimal.valueOf(slippageBps).divide(BPS_DIVISOR, 8, RoundingMode.HALF_UP);
        BigDecimal factor = switch (side) {
            case "BUY" -> BigDecimal.ONE.add(delta);
            case "SELL" -> BigDecimal.ONE.subtract(delta);
            default -> throw new IllegalArgumentException("Unsupported side: " + side);
        };
        return scaleMoney(closePrice.multiply(factor).setScale(DISPLAY_SCALE, RoundingMode.HALF_UP));
    }

    public static BigDecimal grossAmount(BigDecimal price, BigDecimal quantity) {
        Objects.requireNonNull(price, "price");
        Objects.requireNonNull(quantity, "quantity");
        if (price.compareTo(BigDecimal.ZERO) <= 0 || quantity.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("price and quantity must be > 0");
        }
        return scaleMoney(price.multiply(quantity).setScale(DISPLAY_SCALE, RoundingMode.HALF_UP));
    }

    public static BigDecimal tradingFee(BigDecimal grossAmount, BigDecimal feeRate, BigDecimal feeMinAmount) {
        Objects.requireNonNull(grossAmount, "grossAmount");
        Objects.requireNonNull(feeRate, "feeRate");
        Objects.requireNonNull(feeMinAmount, "feeMinAmount");
        if (feeRate.compareTo(BigDecimal.ZERO) < 0 || feeMinAmount.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("feeRate and feeMinAmount must be >= 0");
        }
        BigDecimal computed = grossAmount.multiply(feeRate).setScale(DISPLAY_SCALE, RoundingMode.HALF_UP);
        BigDecimal minScaled = feeMinAmount.setScale(DISPLAY_SCALE, RoundingMode.HALF_UP);
        return scaleMoney(computed.max(minScaled));
    }

    /**
     * Complete signed cash movement for trade.net_cash_effect:
     * BUY = -(gross + fee), SELL = +(gross - fee).
     */
    public static BigDecimal netCashEffect(String side, BigDecimal grossAmount, BigDecimal feeAmount) {
        Objects.requireNonNull(grossAmount, "grossAmount");
        Objects.requireNonNull(feeAmount, "feeAmount");
        return switch (side) {
            case "BUY" -> scaleMoney(grossAmount.add(feeAmount).negate());
            case "SELL" -> scaleMoney(grossAmount.subtract(feeAmount));
            default -> throw new IllegalArgumentException("Unsupported side: " + side);
        };
    }

    public static BigDecimal costRemovedOnSell(BigDecimal costBasisTotal, BigDecimal heldQty, BigDecimal sellQty) {
        Objects.requireNonNull(costBasisTotal, "costBasisTotal");
        Objects.requireNonNull(heldQty, "heldQty");
        Objects.requireNonNull(sellQty, "sellQty");
        if (sellQty.compareTo(BigDecimal.ZERO) <= 0 || sellQty.compareTo(heldQty) > 0) {
            throw new IllegalArgumentException("Invalid sellQty relative to heldQty");
        }
        if (sellQty.compareTo(heldQty) == 0) {
            return scaleMoney(costBasisTotal);
        }
        return costBasisTotal
                .multiply(sellQty)
                .divide(heldQty, MONEY_SCALE, RoundingMode.HALF_UP);
    }

    public static BigDecimal realizedPnl(BigDecimal netCashEffectOnSell, BigDecimal costRemoved) {
        Objects.requireNonNull(netCashEffectOnSell, "netCashEffectOnSell");
        Objects.requireNonNull(costRemoved, "costRemoved");
        return scaleMoney(netCashEffectOnSell.subtract(costRemoved));
    }

    public static BigDecimal scaleMoney(BigDecimal value) {
        return value.setScale(MONEY_SCALE, RoundingMode.HALF_UP);
    }
}

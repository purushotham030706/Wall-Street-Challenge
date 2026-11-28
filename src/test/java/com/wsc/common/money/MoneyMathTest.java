package com.wsc.common.money;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MoneyMathTest {

    @Test
    void buyFeeAndNetCashEffectIncludeMinFee() {
        BigDecimal price = MoneyMath.executionPrice(new BigDecimal("100.00"), "BUY", 0);
        BigDecimal gross = MoneyMath.grossAmount(price, new BigDecimal("10"));
        BigDecimal fee = MoneyMath.tradingFee(gross, new BigDecimal("0.0005"), new BigDecimal("1.00"));
        BigDecimal netCash = MoneyMath.netCashEffect("BUY", gross, fee);

        assertEquals(new BigDecimal("1000.0000"), gross);
        assertEquals(new BigDecimal("1.0000"), fee);
        assertEquals(new BigDecimal("-1001.0000"), netCash);
    }

    @Test
    void largeSellComputesPercentageFeeAndRealizedPnl() {
        BigDecimal price = MoneyMath.executionPrice(new BigDecimal("2500.00"), "SELL", 0);
        BigDecimal gross = MoneyMath.grossAmount(price, new BigDecimal("10"));
        BigDecimal fee = MoneyMath.tradingFee(gross, new BigDecimal("0.0005"), new BigDecimal("1.00"));
        BigDecimal netCash = MoneyMath.netCashEffect("SELL", gross, fee);
        BigDecimal costRemoved = MoneyMath.costRemovedOnSell(new BigDecimal("20000.0000"), new BigDecimal("10"), new BigDecimal("10"));
        BigDecimal realized = MoneyMath.realizedPnl(netCash, costRemoved);

        assertEquals(new BigDecimal("25000.0000"), gross);
        assertEquals(new BigDecimal("12.5000"), fee);
        assertEquals(new BigDecimal("24987.5000"), netCash);
        assertEquals(new BigDecimal("4987.5000"), realized);
    }

    @Test
    void partialSellLeavesExactRemainingCostBasis() {
        BigDecimal costRemoved = MoneyMath.costRemovedOnSell(
                new BigDecimal("10010.0000"),
                new BigDecimal("10"),
                new BigDecimal("4"));
        assertEquals(new BigDecimal("4004.0000"), costRemoved);
        assertThrows(IllegalArgumentException.class, () ->
                MoneyMath.costRemovedOnSell(new BigDecimal("100.0000"), new BigDecimal("2"), new BigDecimal("3")));
    }
}

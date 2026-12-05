package com.wsc.ai;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AiStrategiesTest {

    @Test
    void momentumStrategyHoldsWhenInsufficientHistoryAndBuysOnUptrend() {
        AiStrategy momentum = AiStrategies.forCode("MOMENTUM");

        AiStrategy.StrategySignal shortHist = momentum.evaluate(new AiStrategy.StrategyContext(
                1L, "RELIANCE", List.of(new BigDecimal("100"), new BigDecimal("101")),
                new BigDecimal("101"), BigDecimal.ZERO, new BigDecimal("100000"), BigDecimal.ONE, 15));
        assertEquals("HOLD", shortHist.decision());

        List<BigDecimal> uptrend = new ArrayList<>();
        for (int i = 1; i <= 55; i++) {
            uptrend.add(BigDecimal.valueOf(100 + i * 2L));
        }
        AiStrategy.StrategySignal buy = momentum.evaluate(new AiStrategy.StrategyContext(
                1L, "RELIANCE", uptrend, uptrend.get(uptrend.size() - 1),
                BigDecimal.ZERO, new BigDecimal("100000"), BigDecimal.ONE, 15));
        assertEquals("BUY", buy.decision());
        assertTrue(buy.quantity().signum() > 0);
        assertTrue(buy.rationale().contains("SMA20"));
    }

    @Test
    void meanReversionBuysOversoldDipAndValueBuysDiscountToHigh() {
        AiStrategy quant = AiStrategies.forCode("QUANT");
        List<BigDecimal> flatThenDip = new ArrayList<>();
        for (int i = 0; i < 19; i++) {
            flatThenDip.add(new BigDecimal("100.00"));
        }
        flatThenDip.add(new BigDecimal("85.00"));

        AiStrategy.StrategySignal qBuy = quant.evaluate(new AiStrategy.StrategyContext(
                2L, "TCS", flatThenDip, new BigDecimal("85.00"),
                BigDecimal.ZERO, new BigDecimal("100000"), BigDecimal.ONE, 12));
        assertEquals("BUY", qBuy.decision());

        AiStrategy value = AiStrategies.forCode("VALUE");
        List<BigDecimal> highThenDrop = new ArrayList<>();
        for (int i = 0; i < 30; i++) {
            highThenDrop.add(new BigDecimal("200.00"));
        }
        highThenDrop.add(new BigDecimal("170.00"));
        AiStrategy.StrategySignal vBuy = value.evaluate(new AiStrategy.StrategyContext(
                3L, "INFY", highThenDrop, new BigDecimal("170.00"),
                BigDecimal.ZERO, new BigDecimal("100000"), BigDecimal.ONE, 10));
        assertEquals("BUY", vBuy.decision());
    }
}

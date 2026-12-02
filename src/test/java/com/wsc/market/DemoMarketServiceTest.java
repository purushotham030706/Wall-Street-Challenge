package com.wsc.market;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class DemoMarketServiceTest {

    @Test
    void computesDailyChangePercentageUsingBigDecimal() {
        BigDecimal pctUp = DemoMarketService.computeDailyChangePct(
                new BigDecimal("1050.00"),
                new BigDecimal("1000.00"));
        assertEquals(new BigDecimal("5.00"), pctUp);

        BigDecimal pctDown = DemoMarketService.computeDailyChangePct(
                new BigDecimal("975.00"),
                new BigDecimal("1000.00"));
        assertEquals(new BigDecimal("-2.50"), pctDown);

        assertEquals(new BigDecimal("0.00"), DemoMarketService.computeDailyChangePct(new BigDecimal("100.00"), BigDecimal.ZERO));
    }

    @Test
    void skipsWeekendsWhenAdvancingOrLookingBackTradingDays() {
        LocalDate friday = LocalDate.of(2026, 12, 4);
        LocalDate next = DemoMarketService.nextWeekday(friday);
        assertEquals(DayOfWeek.MONDAY, next.getDayOfWeek());
        assertEquals(LocalDate.of(2026, 12, 7), next);

        LocalDate prev = DemoMarketService.previousWeekday(next);
        assertEquals(DayOfWeek.FRIDAY, prev.getDayOfWeek());
        assertNotEquals(DayOfWeek.SUNDAY, prev.getDayOfWeek());
    }
}

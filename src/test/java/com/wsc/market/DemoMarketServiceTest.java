package com.wsc.market;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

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

    @Test
    void computesSma20Sma50AndEma20IndicatorsAcrossBars() {
        List<DemoMarketService.RawBar> bars = new ArrayList<>();
        LocalDate d = LocalDate.of(2026, 9, 1);
        for (int i = 1; i <= 55; i++) {
            while (d.getDayOfWeek() == DayOfWeek.SATURDAY || d.getDayOfWeek() == DayOfWeek.SUNDAY) {
                d = d.plusDays(1);
            }
            BigDecimal close = BigDecimal.valueOf(100 + i);
            bars.add(new DemoMarketService.RawBar(d, close, close.add(BigDecimal.ONE), close.subtract(BigDecimal.ONE), close, 10000L * i));
            d = d.plusDays(1);
        }

        List<DemoMarketService.OhlcCandle> candles = DemoMarketService.computeIndicators(bars);
        assertEquals(55, candles.size());

        // Bar 0 (index 0): SMA20, SMA50, EMA20 not yet formed
        assertNull(candles.get(0).ema20());
        assertNull(candles.get(0).sma20());
        assertNull(candles.get(0).sma50());

        // Bar 19 (20th bar): SMA20 is avg of 101..120 = 110.50, EMA20 seeded to SMA20
        assertEquals(new BigDecimal("110.50"), candles.get(19).sma20());
        assertEquals(new BigDecimal("110.50"), candles.get(19).ema20());
        assertNull(candles.get(19).sma50());

        // Bar 20 (21st bar): EMA20 updates smoothly
        assertNotNull(candles.get(20).ema20());

        // Bar 49 (50th bar): SMA50 is avg of 101..150 = 125.50
        assertEquals(new BigDecimal("125.50"), candles.get(49).sma50());
    }

    @Test
    void buildChartResponseSlicesTimeframesAndReportsAvailableRange() {
        List<DemoMarketService.RawBar> bars = new ArrayList<>();
        LocalDate d = LocalDate.of(2026, 10, 1);
        for (int i = 0; i < 30; i++) {
            while (d.getDayOfWeek() == DayOfWeek.SATURDAY || d.getDayOfWeek() == DayOfWeek.SUNDAY) {
                d = d.plusDays(1);
            }
            BigDecimal price = BigDecimal.valueOf(200 + i);
            bars.add(new DemoMarketService.RawBar(d, price, price.add(BigDecimal.ONE), price.subtract(BigDecimal.ONE), price, 50000L));
            d = d.plusDays(1);
        }

        DemoMarketService.ChartInstrumentInfo info = new DemoMarketService.ChartInstrumentInfo(
                1L, "TCS", "Tata Consultancy Services", "NSE", "IT", "EQUITY", true);

        DemoMarketService.ChartDataResponse oneWeek = DemoMarketService.buildChartResponse(info, "1W", bars);
        assertTrue(oneWeek.simulated());
        assertEquals("SIMULATED MARKET DATA", oneWeek.dataLabel());
        assertEquals(5, oneWeek.barCount());
        assertEquals(30, oneWeek.totalAvailableBars());
        assertEquals(bars.get(0).date().toString(), oneWeek.availableStartDate());
        assertEquals(bars.get(29).date().toString(), oneWeek.availableEndDate());

        DemoMarketService.ChartDataResponse oneYear = DemoMarketService.buildChartResponse(info, "1Y", bars);
        assertEquals(30, oneYear.barCount());
        assertNotNull(oneYear.timeframeNote());
    }

    @Test
    void computeMarketMoversRanksGainersLosersAndMostActive() {
        List<DemoMarketService.MarketQuote> quotes = List.of(
                quote(1, "AAA", "105.00", "5.00", 1000L),
                quote(2, "BBB", "92.00", "-8.00", 9000L),
                quote(3, "CCC", "112.00", "12.00", 3000L),
                quote(4, "DDD", "98.00", "-2.00", 15000L)
        );

        DemoMarketService.MarketMovers movers = DemoMarketService.computeMarketMovers(quotes, 2);
        assertEquals(2, movers.gainers().size());
        assertEquals("CCC", movers.gainers().get(0).symbol());
        assertEquals("BBB", movers.losers().get(0).symbol());
        assertEquals("DDD", movers.mostActive().get(0).symbol());
    }

    private static DemoMarketService.MarketQuote quote(long id, String symbol, String price, String pct, long vol) {
        return new DemoMarketService.MarketQuote(
                id, symbol, symbol + " Ltd", "EQUITY", "NSE", "IT", true,
                new BigDecimal(price), new BigDecimal("100.00"),
                new BigDecimal(price).subtract(new BigDecimal("100.00")),
                new BigDecimal(pct), vol, BigDecimal.ZERO);
    }
}

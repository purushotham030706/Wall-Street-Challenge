package com.wsc.fx;

import com.wsc.market.MarketSessionService;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.ZoneId;
import java.time.ZonedDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FxServiceTest {

    @Test
    void convertsCurrenciesWithScale4Rounding() {
        BigDecimal usdToInr = FxService.convertAmount(new BigDecimal("100.00"), new BigDecimal("84.50000000"));
        assertEquals(new BigDecimal("8450.0000"), usdToInr);

        BigDecimal jpyToInr = FxService.convertAmount(new BigDecimal("1000"), new BigDecimal("0.56200000"));
        assertEquals(new BigDecimal("562.0000"), jpyToInr);

        assertThrows(IllegalArgumentException.class,
                () -> FxService.convertAmount(new BigDecimal("100.00"), BigDecimal.ZERO));
    }

    @Test
    void resolvesExchangeSessionsAndCurrencySymbols() {
        assertEquals("₹", MarketSessionService.currencySymbol("INR"));
        assertEquals("$", MarketSessionService.currencySymbol("USD"));
        assertEquals("£", MarketSessionService.currencySymbol("GBP"));
        assertEquals("¥", MarketSessionService.currencySymbol("JPY"));
        assertEquals("HK$", MarketSessionService.currencySymbol("HKD"));

        // Wednesday 10:30 AM IST -> NSE open
        ZonedDateTime wedIndia = ZonedDateTime.of(2026, 12, 2, 10, 30, 0, 0, ZoneId.of("Asia/Kolkata"));
        MarketSessionService.ExchangeStatus nse = MarketSessionService.getExchangeStatus("NSE", wedIndia);
        assertTrue(nse.openNow());
        assertEquals("SESSION OPEN", nse.sessionLabel());

        // Saturday -> closed everywhere
        ZonedDateTime satUtc = ZonedDateTime.of(2026, 12, 5, 12, 0, 0, 0, ZoneId.of("UTC"));
        MarketSessionService.ExchangeStatus nasdaqWeekend = MarketSessionService.getExchangeStatus("NASDAQ", satUtc);
        assertFalse(nasdaqWeekend.openNow());
        assertEquals("WEEKEND CLOSED", nasdaqWeekend.sessionLabel());
    }
}

package com.wsc.ingestion;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HistoricalDataValidatorTest {

    @Test
    void rejectsDuplicatesBadOhlcNegativeVolumeAndInsufficientSessions() {
        List<HistoricalDataValidator.OhlcvRow> rows = List.of(
                new HistoricalDataValidator.OhlcvRow(
                        "NSE", "RELIANCE", LocalDate.of(2025, 1, 2),
                        bd("100"), bd("105"), bd("99"), bd("102"), bd("102"), 1000L),
                new HistoricalDataValidator.OhlcvRow(
                        "NSE", "RELIANCE", LocalDate.of(2025, 1, 2),
                        bd("101"), bd("106"), bd("100"), bd("103"), bd("103"), 500L),
                new HistoricalDataValidator.OhlcvRow(
                        "NSE", "RELIANCE", LocalDate.of(2025, 1, 3),
                        bd("110"), bd("105"), bd("99"), bd("102"), bd("102"), -1L)
        );

        HistoricalDataValidator validator = new HistoricalDataValidator();
        var report = validator.validateBatch(rows, Set.of("NSE:RELIANCE"), LocalDate.of(2025, 12, 31), true);

        assertFalse(report.valid());
        assertTrue(report.errors().stream().anyMatch(e -> e.contains("duplicate date")));
        assertTrue(report.errors().stream().anyMatch(e -> e.contains("open_price outside")));
        assertTrue(report.errors().stream().anyMatch(e -> e.contains("insufficient trading sessions")));
    }

    @Test
    void acceptsAtLeast260ChronologicalTradingSessions() {
        List<HistoricalDataValidator.OhlcvRow> rows = new ArrayList<>();
        LocalDate d = LocalDate.of(2024, 1, 1);
        while (rows.size() < 260) {
            if (d.getDayOfWeek().getValue() <= 5) {
                rows.add(new HistoricalDataValidator.OhlcvRow(
                        "NSE", "TCS", d,
                        bd("3500"), bd("3550"), bd("3480"), bd("3520"), bd("3520"), 25000L));
            }
            d = d.plusDays(1);
        }

        HistoricalDataValidator validator = new HistoricalDataValidator();
        var report = validator.validateBatch(rows, Set.of("NSE:TCS"), LocalDate.of(2025, 12, 31), true);

        assertTrue(report.valid(), () -> "Unexpected errors: " + report.errors());
    }

    private static BigDecimal bd(String val) {
        return new BigDecimal(val);
    }
}

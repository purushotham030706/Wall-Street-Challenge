package com.wsc.ingestion;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Validates imported historical OHLCV market data before writing to price_history
 * and checks AI strategy readiness (>= 260 valid daily trading sessions per instrument).
 * Never fabricates missing trading sessions or prices.
 */
public final class HistoricalDataValidator {

    public static final int MIN_TRADING_SESSIONS_FOR_AI = 260;
    private static final int MAX_UNFLAGGED_WEEKDAY_GAP = 5;

    public record OhlcvRow(
            String exchangeCode,
            String symbol,
            LocalDate priceDate,
            BigDecimal open,
            BigDecimal high,
            BigDecimal low,
            BigDecimal close,
            BigDecimal adjClose,
            long volume) {
    }

    public record ValidationReport(
            boolean valid,
            List<String> errors,
            List<String> warnings,
            Map<String, Integer> sessionCountsByInstrument) {
    }

    public ValidationReport validateBatch(
            List<OhlcvRow> rows,
            Set<String> validInstrumentKeys,
            LocalDate maxAllowedHistoricalDate,
            boolean enforceMinimumSessionsForAllInstruments) {
        Objects.requireNonNull(rows, "rows");
        Objects.requireNonNull(validInstrumentKeys, "validInstrumentKeys");

        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        Map<String, LocalDate> lastDateByInstrument = new HashMap<>();
        Map<String, Integer> countByInstrument = new HashMap<>();
        Set<String> seenSymbolDates = new HashSet<>();

        for (int i = 0; i < rows.size(); i++) {
            OhlcvRow row = rows.get(i);
            String rowRef = "row[" + i + "]";

            if (row == null) {
                errors.add(rowRef + ": null row");
                continue;
            }

            String symbol = row.symbol() == null ? "" : row.symbol().trim();
            String exch = row.exchangeCode() == null ? "" : row.exchangeCode().trim();
            String instrumentKey = exch + ":" + symbol;

            if (symbol.isEmpty() || exch.isEmpty() || !validInstrumentKeys.contains(instrumentKey)) {
                errors.add(rowRef + ": unknown or inactive instrument " + instrumentKey);
                continue;
            }
            if (row.priceDate() == null) {
                errors.add(rowRef + " (" + instrumentKey + "): missing price_date");
                continue;
            }
            if (maxAllowedHistoricalDate != null && row.priceDate().isAfter(maxAllowedHistoricalDate)) {
                errors.add(rowRef + " (" + instrumentKey + "): price_date " + row.priceDate()
                        + " is after cutoff " + maxAllowedHistoricalDate);
                continue;
            }

            String uniqueKey = instrumentKey + "@" + row.priceDate();
            if (!seenSymbolDates.add(uniqueKey)) {
                errors.add(rowRef + " (" + instrumentKey + "): duplicate date " + row.priceDate());
                continue;
            }

            LocalDate prevDate = lastDateByInstrument.get(instrumentKey);
            if (prevDate != null) {
                if (!row.priceDate().isAfter(prevDate)) {
                    errors.add(rowRef + " (" + instrumentKey + "): non-chronological date "
                            + row.priceDate() + " following " + prevDate);
                    continue;
                }
                long weekdayGap = countWeekdaysBetween(prevDate, row.priceDate());
                if (weekdayGap > MAX_UNFLAGGED_WEEKDAY_GAP) {
                    warnings.add(rowRef + " (" + instrumentKey + "): " + weekdayGap
                            + " missing weekday sessions between " + prevDate + " and " + row.priceDate()
                            + " (do not fabricate missing sessions)");
                }
            }

            if (!isValidOhlc(row, rowRef, instrumentKey, errors)) {
                continue;
            }
            if (row.volume() < 0) {
                errors.add(rowRef + " (" + instrumentKey + "): negative volume " + row.volume());
                continue;
            }

            lastDateByInstrument.put(instrumentKey, row.priceDate());
            countByInstrument.merge(instrumentKey, 1, Integer::sum);
        }

        if (enforceMinimumSessionsForAllInstruments) {
            for (String instrumentKey : validInstrumentKeys) {
                int sessions = countByInstrument.getOrDefault(instrumentKey, 0);
                if (sessions < MIN_TRADING_SESSIONS_FOR_AI) {
                    errors.add(instrumentKey + ": insufficient trading sessions (" + sessions
                            + " < required " + MIN_TRADING_SESSIONS_FOR_AI + ")");
                }
            }
        }

        return new ValidationReport(errors.isEmpty(), List.copyOf(errors), List.copyOf(warnings), Map.copyOf(countByInstrument));
    }

    private static boolean isValidOhlc(OhlcvRow row, String rowRef, String instrumentKey, List<String> errors) {
        if (row.open() == null || row.high() == null || row.low() == null || row.close() == null) {
            errors.add(rowRef + " (" + instrumentKey + "): null OHLC price");
            return false;
        }
        if (row.low().compareTo(BigDecimal.ZERO) <= 0) {
            errors.add(rowRef + " (" + instrumentKey + "): low_price must be > 0");
            return false;
        }
        if (row.high().compareTo(row.low()) < 0) {
            errors.add(rowRef + " (" + instrumentKey + "): high_price < low_price");
            return false;
        }
        if (row.open().compareTo(row.low()) < 0 || row.open().compareTo(row.high()) > 0) {
            errors.add(rowRef + " (" + instrumentKey + "): open_price outside [low, high]");
            return false;
        }
        if (row.close().compareTo(row.low()) < 0 || row.close().compareTo(row.high()) > 0) {
            errors.add(rowRef + " (" + instrumentKey + "): close_price outside [low, high]");
            return false;
        }
        if (row.adjClose() != null && row.adjClose().compareTo(BigDecimal.ZERO) <= 0) {
            errors.add(rowRef + " (" + instrumentKey + "): adj_close_price must be > 0 when present");
            return false;
        }
        return true;
    }

    private static long countWeekdaysBetween(LocalDate startExclusive, LocalDate endExclusive) {
        long days = ChronoUnit.DAYS.between(startExclusive, endExclusive);
        if (days <= 1) {
            return 0;
        }
        long weekdays = 0;
        LocalDate d = startExclusive.plusDays(1);
        while (d.isBefore(endExclusive)) {
            DayOfWeek dow = d.getDayOfWeek();
            if (dow != DayOfWeek.SATURDAY && dow != DayOfWeek.SUNDAY) {
                weekdays++;
            }
            d = d.plusDays(1);
        }
        return weekdays;
    }
}

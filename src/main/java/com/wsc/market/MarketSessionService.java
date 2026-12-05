package com.wsc.market;

import java.time.DayOfWeek;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;

/**
 * Exchange session, timezone, and market-scope metadata for Indian and Global markets.
 */
public final class MarketSessionService {

    public enum MarketScope {
        INDIA,
        GLOBAL,
        ALL;

        public static MarketScope parse(String raw) {
            if (raw == null) {
                return ALL;
            }
            return switch (raw.trim().toUpperCase()) {
                case "INDIA", "IN" -> INDIA;
                case "GLOBAL", "INTL" -> GLOBAL;
                default -> ALL;
            };
        }
    }

    public record ExchangeStatus(
            String exchangeCode,
            String exchangeName,
            String countryCode,
            String currencyCode,
            String timezone,
            String localTimeFormatted,
            boolean openNow,
            String sessionLabel) {
    }

    private record ExchangeHours(int openMinutes, int closeMinutes, String name, String country, String currency, String zone) {
    }

    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm z");

    private static final Map<String, ExchangeHours> EXCHANGES = Map.of(
            "NSE", new ExchangeHours(9 * 60 + 15, 15 * 60 + 30, "National Stock Exchange of India", "IN", "INR", "Asia/Kolkata"),
            "BSE", new ExchangeHours(9 * 60 + 15, 15 * 60 + 30, "BSE Limited", "IN", "INR", "Asia/Kolkata"),
            "NASDAQ", new ExchangeHours(9 * 60 + 30, 16 * 60, "Nasdaq", "US", "USD", "America/New_York"),
            "NYSE", new ExchangeHours(9 * 60 + 30, 16 * 60, "New York Stock Exchange", "US", "USD", "America/New_York"),
            "LSE", new ExchangeHours(8 * 60, 16 * 60 + 30, "London Stock Exchange", "GB", "GBP", "Europe/London"),
            "TSE", new ExchangeHours(9 * 60, 15 * 60, "Tokyo Stock Exchange", "JP", "JPY", "Asia/Tokyo"),
            "HKEX", new ExchangeHours(9 * 60 + 30, 16 * 60, "Hong Kong Stock Exchange", "HK", "HKD", "Asia/Hong_Kong")
    );

    private MarketSessionService() {
    }

    public static ExchangeStatus getExchangeStatus(String exchangeCode) {
        return getExchangeStatus(exchangeCode, ZonedDateTime.now());
    }

    public static ExchangeStatus getExchangeStatus(String exchangeCode, ZonedDateTime now) {
        String code = exchangeCode == null ? "NSE" : exchangeCode.trim().toUpperCase();
        ExchangeHours info = EXCHANGES.getOrDefault(code, EXCHANGES.get("NSE"));
        ZonedDateTime local = now.withZoneSameInstant(ZoneId.of(info.zone()));
        DayOfWeek dow = local.getDayOfWeek();
        boolean weekday = dow != DayOfWeek.SATURDAY && dow != DayOfWeek.SUNDAY;
        int minuteOfDay = local.getHour() * 60 + local.getMinute();
        boolean open = weekday && minuteOfDay >= info.openMinutes() && minuteOfDay < info.closeMinutes();
        String label = !weekday ? "WEEKEND CLOSED" : (open ? "SESSION OPEN" : "AFTER HOURS");
        return new ExchangeStatus(
                code,
                info.name(),
                info.country(),
                info.currency(),
                info.zone(),
                local.format(TIME_FMT),
                open,
                label);
    }

    public static String currencySymbol(String currencyCode) {
        if (currencyCode == null) {
            return "₹";
        }
        return switch (currencyCode.trim().toUpperCase()) {
            case "INR" -> "₹";
            case "USD" -> "$";
            case "GBP" -> "£";
            case "EUR" -> "€";
            case "JPY" -> "¥";
            case "HKD" -> "HK$";
            default -> currencyCode + " ";
        };
    }
}

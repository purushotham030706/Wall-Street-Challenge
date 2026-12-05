package com.wsc.fx;

import com.wsc.common.tx.TransactionManager;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Multi-currency FX rate lookup and BigDecimal conversion service backed by fx_rate.
 */
public class FxService {

    public record FxQuote(
            String baseCurrency,
            String quoteCurrency,
            BigDecimal rate,
            LocalDate rateDate,
            String sourceLabel) {
    }

    private static final Map<String, BigDecimal> FALLBACK_TO_INR = Map.of(
            "INR", BigDecimal.ONE.setScale(8, RoundingMode.HALF_UP),
            "USD", new BigDecimal("84.50000000"),
            "GBP", new BigDecimal("107.25000000"),
            "EUR", new BigDecimal("89.40000000"),
            "JPY", new BigDecimal("0.56200000"),
            "HKD", new BigDecimal("10.86000000")
    );

    private final TransactionManager txManager;

    public FxService(TransactionManager txManager) {
        this.txManager = Objects.requireNonNull(txManager, "txManager");
    }

    public FxQuote getRate(String fromCurrency, String toCurrency, LocalDate asOfDate) throws SQLException {
        return txManager.inTransaction(conn -> getRateInConnection(conn, fromCurrency, toCurrency, asOfDate));
    }

    public FxQuote getRateInConnection(Connection conn, String fromCurrency, String toCurrency, LocalDate asOfDate)
            throws SQLException {
        String from = normalize(fromCurrency);
        String to = normalize(toCurrency);
        LocalDate target = asOfDate != null ? asOfDate : LocalDate.now();
        if (from.equals(to)) {
            return new FxQuote(from, to, BigDecimal.ONE.setScale(8, RoundingMode.HALF_UP), target, "IDENTITY");
        }

        String directSql = """
                SELECT rate, rate_date
                FROM fx_rate
                WHERE base_currency = ? AND quote_currency = ? AND rate_date <= ?
                ORDER BY rate_date DESC
                LIMIT 1
                """;
        try (PreparedStatement ps = conn.prepareStatement(directSql)) {
            ps.setString(1, from);
            ps.setString(2, to);
            ps.setObject(3, target);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return new FxQuote(from, to, rs.getBigDecimal("rate"), rs.getObject("rate_date", LocalDate.class), "DB_FX_RATE");
                }
            }
        }

        // Try inverse rate if stored
        try (PreparedStatement ps = conn.prepareStatement(directSql)) {
            ps.setString(1, to);
            ps.setString(2, from);
            ps.setObject(3, target);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    BigDecimal inv = BigDecimal.ONE.divide(rs.getBigDecimal("rate"), 8, RoundingMode.HALF_UP);
                    return new FxQuote(from, to, inv, rs.getObject("rate_date", LocalDate.class), "DB_FX_INVERSE");
                }
            }
        }

        // Cross via INR fallback
        BigDecimal fromInr = FALLBACK_TO_INR.get(from);
        BigDecimal toInr = FALLBACK_TO_INR.get(to);
        if (fromInr != null && toInr != null) {
            BigDecimal cross = fromInr.divide(toInr, 8, RoundingMode.HALF_UP);
            return new FxQuote(from, to, cross, target, "REFERENCE_FALLBACK");
        }

        throw new IllegalStateException("No FX rate available for " + from + " -> " + to);
    }

    public Map<String, FxQuote> getRatesToBase(String baseCurrency, LocalDate asOfDate) throws SQLException {
        String base = normalize(baseCurrency);
        return txManager.inTransaction(conn -> {
            Map<String, FxQuote> map = new LinkedHashMap<>();
            for (String ccy : new String[]{"INR", "USD", "GBP", "EUR", "JPY", "HKD"}) {
                map.put(ccy, getRateInConnection(conn, ccy, base, asOfDate));
            }
            return map;
        });
    }

    public static BigDecimal convertAmount(BigDecimal amount, BigDecimal rate) {
        Objects.requireNonNull(amount, "amount");
        Objects.requireNonNull(rate, "rate");
        if (rate.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("FX rate must be positive");
        }
        return amount.multiply(rate).setScale(4, RoundingMode.HALF_UP);
    }

    private static String normalize(String ccy) {
        if (ccy == null || ccy.isBlank()) {
            return "INR";
        }
        return ccy.trim().toUpperCase();
    }
}

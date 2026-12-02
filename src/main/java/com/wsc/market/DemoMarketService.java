package com.wsc.market;

import com.wsc.common.tx.TransactionManager;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;

/**
 * Deterministic simulated market data provider backed by price_path and price_path_bar.
 * Generates clearly labelled synthetic prices strictly in price_path_bar (never price_history).
 */
public class DemoMarketService {

    public static final LocalDate DEFAULT_BASE_DATE = LocalDate.of(2026, 12, 1);
    private static final long WORLD_SEED = 20261201L;
    private static final BigDecimal FLOOR_PRICE = new BigDecimal("5.0000");

    private static final Map<String, BigDecimal> BASE_PRICES = Map.ofEntries(
            Map.entry("RELIANCE", new BigDecimal("1295.50")),
            Map.entry("TCS", new BigDecimal("4120.00")),
            Map.entry("HDFCBANK", new BigDecimal("1748.25")),
            Map.entry("INFY", new BigDecimal("1882.40")),
            Map.entry("ICICIBANK", new BigDecimal("1292.10")),
            Map.entry("HINDUNILVR", new BigDecimal("2485.00")),
            Map.entry("ITC", new BigDecimal("478.60")),
            Map.entry("SBIN", new BigDecimal("834.75")),
            Map.entry("BHARTIARTL", new BigDecimal("1612.30")),
            Map.entry("KOTAKBANK", new BigDecimal("1765.90")),
            Map.entry("LT", new BigDecimal("3640.00")),
            Map.entry("AXISBANK", new BigDecimal("1158.40")),
            Map.entry("ASIANPAINT", new BigDecimal("2510.20")),
            Map.entry("MARUTI", new BigDecimal("11240.00")),
            Map.entry("SUNPHARMA", new BigDecimal("1825.60")),
            Map.entry("TITAN", new BigDecimal("3315.00")),
            Map.entry("ULTRACEMCO", new BigDecimal("11390.00")),
            Map.entry("BAJFINANCE", new BigDecimal("6840.50")),
            Map.entry("NESTLEIND", new BigDecimal("2268.00")),
            Map.entry("WIPRO", new BigDecimal("578.30")),
            Map.entry("HCLTECH", new BigDecimal("1864.00")),
            Map.entry("TECHM", new BigDecimal("1718.90")),
            Map.entry("NTPC", new BigDecimal("368.40")),
            Map.entry("POWERGRID", new BigDecimal("324.80")),
            Map.entry("ONGC", new BigDecimal("258.90")),
            Map.entry("TATAMOTORS", new BigDecimal("792.50")),
            Map.entry("TATASTEEL", new BigDecimal("146.30")),
            Map.entry("JSWSTEEL", new BigDecimal("968.20")),
            Map.entry("ADANIPORTS", new BigDecimal("1215.40")),
            Map.entry("COALINDIA", new BigDecimal("416.80")),
            Map.entry("M&M", new BigDecimal("2985.00")),
            Map.entry("BAJAJFINSV", new BigDecimal("1624.50")),
            Map.entry("DRREDDY", new BigDecimal("1218.70")),
            Map.entry("CIPLA", new BigDecimal("1512.40")),
            Map.entry("DIVISLAB", new BigDecimal("5940.00")),
            Map.entry("EICHERMOT", new BigDecimal("4860.00")),
            Map.entry("GRASIM", new BigDecimal("2645.30")),
            Map.entry("HEROMOTOCO", new BigDecimal("4710.00")),
            Map.entry("BRITANNIA", new BigDecimal("4920.00")),
            Map.entry("INDUSINDBK", new BigDecimal("1012.60")),
            Map.entry("NIFTYBEES", new BigDecimal("268.40")),
            Map.entry("BANKBEES", new BigDecimal("524.10")),
            Map.entry("JUNIORBEES", new BigDecimal("718.50")),
            Map.entry("ITBEES", new BigDecimal("44.80")),
            Map.entry("GOLDBEES", new BigDecimal("63.20")),
            Map.entry("LIQUIDBEES", new BigDecimal("1000.00")),
            Map.entry("CPSEETF", new BigDecimal("91.40")),
            Map.entry("PHARMABEES", new BigDecimal("22.65")),
            Map.entry("AUTOBEES", new BigDecimal("238.90")),
            Map.entry("GILT5YBEES", new BigDecimal("59.80")),
            Map.entry("NIFTY50", new BigDecimal("24250.40")),
            Map.entry("SENSEX", new BigDecimal("79842.15"))
    );

    public record WorldPathInfo(long pricePathId, LocalDate baseDate) {
    }

    public record MarketQuote(
            long instrumentId,
            String symbol,
            String name,
            String instrumentType,
            String exchangeCode,
            String sectorName,
            boolean tradable,
            BigDecimal currentPrice,
            BigDecimal previousClose,
            BigDecimal dailyChangePct,
            BigDecimal heldQuantity) {
    }

    private final TransactionManager txManager;

    public DemoMarketService(TransactionManager txManager) {
        this.txManager = Objects.requireNonNull(txManager, "txManager");
    }

    /**
     * Ensures an ACTIVE WORLD price_path exists with deterministic bars for prevDate and baseDate.
     */
    public WorldPathInfo ensureWorldPathAndBars(Connection conn) throws SQLException {
        Long pathId = null;
        LocalDate baseDate = null;
        String findSql = """
                SELECT id, base_date
                FROM price_path
                WHERE kind = 'WORLD' AND status = 'ACTIVE'
                ORDER BY id
                LIMIT 1
                FOR UPDATE
                """;
        try (PreparedStatement ps = conn.prepareStatement(findSql);
             ResultSet rs = ps.executeQuery()) {
            if (rs.next()) {
                pathId = rs.getLong("id");
                baseDate = rs.getObject("base_date", LocalDate.class);
            }
        }

        if (pathId == null) {
            baseDate = DEFAULT_BASE_DATE;
            String insertPathSql = """
                    INSERT INTO price_path (kind, seed, base_date, max_generated_date, generator_version, status)
                    VALUES ('WORLD', ?, ?, ?, 'demo-gbm-v1', 'ACTIVE')
                    """;
            try (PreparedStatement ps = conn.prepareStatement(insertPathSql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setLong(1, WORLD_SEED);
                ps.setObject(2, baseDate);
                ps.setObject(3, baseDate);
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    keys.next();
                    pathId = keys.getLong(1);
                }
            }
        }

        LocalDate prevTradingDay = previousWeekday(baseDate);
        ensureBarsForDate(conn, pathId, prevTradingDay);
        ensureBarsForDate(conn, pathId, baseDate);
        return new WorldPathInfo(pathId, baseDate);
    }

    /**
     * Advances the user's active CAREER simulation by 1 weekday and generates deterministic bars for that date.
     */
    public LocalDate advanceCareerDay(long userId) throws SQLException {
        return txManager.inTransaction(conn -> {
            long simId;
            long pathId;
            LocalDate currentSimDate;
            String simSql = """
                    SELECT id, price_path_id, sim_date
                    FROM simulation
                    WHERE user_id = ? AND kind = 'CAREER' AND status = 'ACTIVE'
                    FOR UPDATE
                    """;
            try (PreparedStatement ps = conn.prepareStatement(simSql)) {
                ps.setLong(1, userId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        throw new IllegalStateException("Active career simulation not found.");
                    }
                    simId = rs.getLong("id");
                    pathId = rs.getLong("price_path_id");
                    currentSimDate = rs.getObject("sim_date", LocalDate.class);
                }
            }

            LocalDate nextDate = nextWeekday(currentSimDate);
            ensureBarsForDate(conn, pathId, currentSimDate);
            ensureBarsForDate(conn, pathId, nextDate);

            String updateSimSql = """
                    UPDATE simulation
                    SET sim_date = ?, version = version + 1, last_advanced_at = UTC_TIMESTAMP(3)
                    WHERE id = ?
                    """;
            try (PreparedStatement ps = conn.prepareStatement(updateSimSql)) {
                ps.setObject(1, nextDate);
                ps.setLong(2, simId);
                ps.executeUpdate();
            }

            String updatePathSql = """
                    UPDATE price_path
                    SET max_generated_date = GREATEST(COALESCE(max_generated_date, ?), ?)
                    WHERE id = ?
                    """;
            try (PreparedStatement ps = conn.prepareStatement(updatePathSql)) {
                ps.setObject(1, nextDate);
                ps.setObject(2, nextDate);
                ps.setLong(3, pathId);
                ps.executeUpdate();
            }
            return nextDate;
        });
    }

    /**
     * Lists market instruments with simulated close price, previous close, daily % change, and user holdings.
     */
    public List<MarketQuote> listMarketQuotes(long userId, String searchQuery, String typeFilter) throws SQLException {
        return txManager.inTransaction(conn -> {
            long pathId;
            long accountId;
            LocalDate simDate;
            String simSql = """
                    SELECT s.price_path_id, s.sim_date, ta.id AS account_id
                    FROM simulation s
                    JOIN trading_account ta ON ta.simulation_id = s.id AND ta.user_id = s.user_id AND ta.account_type = 'CAREER'
                    WHERE s.user_id = ? AND s.kind = 'CAREER' AND s.status = 'ACTIVE'
                    """;
            try (PreparedStatement ps = conn.prepareStatement(simSql)) {
                ps.setLong(1, userId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        return List.of();
                    }
                    pathId = rs.getLong("price_path_id");
                    simDate = rs.getObject("sim_date", LocalDate.class);
                    accountId = rs.getLong("account_id");
                }
            }

            ensureBarsForDate(conn, pathId, previousWeekday(simDate));
            ensureBarsForDate(conn, pathId, simDate);

            String sql = """
                    SELECT i.id, i.symbol, i.name, it.code AS type_code, ex.code AS exch_code,
                           COALESCE(sec.name, 'Index') AS sector_name, i.is_tradable,
                           cur.close_price AS cur_close,
                           prev.close_price AS prev_close,
                           COALESCE(h.quantity, 0.000000) AS held_qty
                    FROM instrument i
                    JOIN instrument_type it ON it.id = i.instrument_type_id
                    JOIN exchange ex ON ex.id = i.exchange_id
                    LEFT JOIN sector sec ON sec.id = i.sector_id
                    JOIN price_path_bar cur
                      ON cur.price_path_id = ? AND cur.instrument_id = i.id AND cur.bar_date = ?
                    LEFT JOIN price_path_bar prev
                      ON prev.price_path_id = ? AND prev.instrument_id = i.id AND prev.bar_date = (
                          SELECT MAX(p2.bar_date)
                          FROM price_path_bar p2
                          WHERE p2.price_path_id = ? AND p2.instrument_id = i.id AND p2.bar_date < ?
                      )
                    LEFT JOIN holding h
                      ON h.trading_account_id = ? AND h.instrument_id = i.id
                    WHERE i.is_active = 1
                    ORDER BY i.is_tradable DESC, it.code ASC, i.symbol ASC
                    """;

            String normalizedSearch = searchQuery == null ? "" : searchQuery.trim().toLowerCase();
            String normalizedType = typeFilter == null ? "" : typeFilter.trim().toUpperCase();

            List<MarketQuote> quotes = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setLong(1, pathId);
                ps.setObject(2, simDate);
                ps.setLong(3, pathId);
                ps.setLong(4, pathId);
                ps.setObject(5, simDate);
                ps.setLong(6, accountId);

                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        String symbol = rs.getString("symbol");
                        String name = rs.getString("name");
                        String typeCode = rs.getString("type_code");

                        if (!normalizedSearch.isEmpty()
                                && !symbol.toLowerCase().contains(normalizedSearch)
                                && !name.toLowerCase().contains(normalizedSearch)) {
                            continue;
                        }
                        if (!normalizedType.isEmpty() && !"ALL".equals(normalizedType)
                                && !typeCode.equalsIgnoreCase(normalizedType)) {
                            continue;
                        }

                        BigDecimal curClose = rs.getBigDecimal("cur_close").setScale(2, RoundingMode.HALF_UP);
                        BigDecimal rawPrev = rs.getBigDecimal("prev_close");
                        BigDecimal prevClose = rawPrev != null ? rawPrev.setScale(2, RoundingMode.HALF_UP) : curClose;
                        BigDecimal dailyChangePct = computeDailyChangePct(curClose, prevClose);
                        BigDecimal heldQty = rs.getBigDecimal("held_qty");

                        quotes.add(new MarketQuote(
                                rs.getLong("id"),
                                symbol,
                                name,
                                typeCode,
                                rs.getString("exch_code"),
                                rs.getString("sector_name"),
                                rs.getBoolean("is_tradable"),
                                curClose,
                                prevClose,
                                dailyChangePct,
                                heldQty));
                    }
                }
            }
            return quotes;
        });
    }

    public static BigDecimal computeDailyChangePct(BigDecimal currentPrice, BigDecimal previousClose) {
        if (currentPrice == null || previousClose == null || previousClose.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return currentPrice.subtract(previousClose)
                .multiply(new BigDecimal("100"))
                .divide(previousClose, 2, RoundingMode.HALF_UP);
    }

    public static LocalDate nextWeekday(LocalDate date) {
        LocalDate d = date.plusDays(1);
        while (d.getDayOfWeek() == DayOfWeek.SATURDAY || d.getDayOfWeek() == DayOfWeek.SUNDAY) {
            d = d.plusDays(1);
        }
        return d;
    }

    public static LocalDate previousWeekday(LocalDate date) {
        LocalDate d = date.minusDays(1);
        while (d.getDayOfWeek() == DayOfWeek.SATURDAY || d.getDayOfWeek() == DayOfWeek.SUNDAY) {
            d = d.minusDays(1);
        }
        return d;
    }

    private void ensureBarsForDate(Connection conn, long pathId, LocalDate barDate) throws SQLException {
        String countSql = "SELECT COUNT(*) FROM price_path_bar WHERE price_path_id = ? AND bar_date = ?";
        try (PreparedStatement ps = conn.prepareStatement(countSql)) {
            ps.setLong(1, pathId);
            ps.setObject(2, barDate);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next() && rs.getInt(1) >= 52) {
                    return;
                }
            }
        }

        String instSql = """
                SELECT i.id, i.symbol,
                       (SELECT b.close_price
                        FROM price_path_bar b
                        WHERE b.price_path_id = ? AND b.instrument_id = i.id AND b.bar_date < ?
                        ORDER BY b.bar_date DESC
                        LIMIT 1) AS prev_close
                FROM instrument i
                WHERE i.is_active = 1
                """;
        String insertSql = """
                INSERT IGNORE INTO price_path_bar
                  (price_path_id, instrument_id, bar_date, open_price, high_price, low_price, close_price, volume)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """;

        try (PreparedStatement sel = conn.prepareStatement(instSql);
             PreparedStatement ins = conn.prepareStatement(insertSql)) {
            sel.setLong(1, pathId);
            sel.setObject(2, barDate);
            try (ResultSet rs = sel.executeQuery()) {
                while (rs.next()) {
                    long instId = rs.getLong("id");
                    String symbol = rs.getString("symbol");
                    BigDecimal prevClose = rs.getBigDecimal("prev_close");
                    BigDecimal anchor = prevClose != null ? prevClose : basePriceForSymbol(symbol);

                    OhlcBar bar = generateDeterministicBar(instId, symbol, barDate, anchor);
                    ins.setLong(1, pathId);
                    ins.setLong(2, instId);
                    ins.setObject(3, barDate);
                    ins.setBigDecimal(4, bar.open());
                    ins.setBigDecimal(5, bar.high());
                    ins.setBigDecimal(6, bar.low());
                    ins.setBigDecimal(7, bar.close());
                    ins.setLong(8, bar.volume());
                    ins.addBatch();
                }
            }
            ins.executeBatch();
        }
    }

    private record OhlcBar(BigDecimal open, BigDecimal high, BigDecimal low, BigDecimal close, long volume) {
    }

    private static OhlcBar generateDeterministicBar(long instId, String symbol, LocalDate date, BigDecimal anchor) {
        long seed = WORLD_SEED ^ (instId * 31L) ^ date.toEpochDay() ^ (symbol.hashCode() * 17L);
        Random rng = new Random(seed);

        // Deterministic daily return between -2.4% and +2.6%
        double pct = -0.024 + (rng.nextDouble() * 0.050);
        BigDecimal close = anchor.multiply(BigDecimal.valueOf(1.0 + pct))
                .setScale(4, RoundingMode.HALF_UP)
                .max(FLOOR_PRICE);

        double openPct = -0.008 + (rng.nextDouble() * 0.016);
        BigDecimal open = anchor.multiply(BigDecimal.valueOf(1.0 + openPct))
                .setScale(4, RoundingMode.HALF_UP)
                .max(FLOOR_PRICE);

        BigDecimal maxOC = open.max(close);
        BigDecimal minOC = open.min(close);
        BigDecimal high = maxOC.multiply(BigDecimal.valueOf(1.0 + rng.nextDouble() * 0.012))
                .setScale(4, RoundingMode.HALF_UP);
        BigDecimal low = minOC.multiply(BigDecimal.valueOf(1.0 - rng.nextDouble() * 0.012))
                .setScale(4, RoundingMode.HALF_UP)
                .max(FLOOR_PRICE);

        long volume = 50_000L + Math.abs(rng.nextInt(950_000));
        return new OhlcBar(open, high, low, close, volume);
    }

    private static BigDecimal basePriceForSymbol(String symbol) {
        BigDecimal mapped = BASE_PRICES.get(symbol);
        if (mapped != null) {
            return mapped.setScale(4, RoundingMode.HALF_UP);
        }
        int fallback = 250 + Math.abs(symbol.hashCode() % 1800);
        return BigDecimal.valueOf(fallback).setScale(4, RoundingMode.HALF_UP);
    }
}

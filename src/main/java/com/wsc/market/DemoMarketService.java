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
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;

/**
 * Deterministic simulated market data provider backed by price_path and price_path_bar.
 * Generates clearly labelled synthetic OHLCV bars strictly in price_path_bar (never price_history),
 * computes technical indicators (SMA 20, SMA 50, EMA 20) in Java, and supports market filtering/movers.
 */
public class DemoMarketService {

    public static final LocalDate DEFAULT_BASE_DATE = LocalDate.of(2026, 12, 1);
    private static final int INITIAL_SIM_SESSIONS = 260;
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
            Map.entry("JIOFIN", new BigDecimal("328.40")),
            Map.entry("ADANIENT", new BigDecimal("2495.00")),
            Map.entry("HAL", new BigDecimal("4280.00")),
            Map.entry("BEL", new BigDecimal("312.50")),
            Map.entry("SIEMENS", new BigDecimal("7140.00")),
            Map.entry("DMART", new BigDecimal("3780.00")),
            Map.entry("TRENT", new BigDecimal("6640.00")),
            Map.entry("LICI", new BigDecimal("945.20")),
            Map.entry("SBILIFE", new BigDecimal("1540.00")),
            Map.entry("HDFCLIFE", new BigDecimal("642.80")),
            Map.entry("HINDALCO", new BigDecimal("668.40")),
            Map.entry("VEDL", new BigDecimal("462.10")),
            Map.entry("DLF", new BigDecimal("824.50")),
            Map.entry("LTIM", new BigDecimal("6180.00")),
            Map.entry("NIFTYBEES", new BigDecimal("268.40")),
            Map.entry("BANKBEES", new BigDecimal("524.10")),
            Map.entry("JUNIORBEES", new BigDecimal("718.50")),
            Map.entry("ITBEES", new BigDecimal("44.80")),
            Map.entry("GOLDBEES", new BigDecimal("63.20")),
            Map.entry("LIQUIDBEES", new BigDecimal("1000.00")),
            Map.entry("CPSEETF", new BigDecimal("91.40")),
            Map.entry("NIFTY50", new BigDecimal("24250.40")),
            Map.entry("SENSEX", new BigDecimal("79842.15")),
            Map.entry("NIFTYBANK", new BigDecimal("52140.80")),
            Map.entry("NIFTYIT", new BigDecimal("43680.25")),
            Map.entry("NIFTYMID100", new BigDecimal("56420.10")),
            Map.entry("AAPL", new BigDecimal("237.33")),
            Map.entry("MSFT", new BigDecimal("428.50")),
            Map.entry("NVDA", new BigDecimal("141.20")),
            Map.entry("GOOGL", new BigDecimal("176.80")),
            Map.entry("AMZN", new BigDecimal("212.40")),
            Map.entry("META", new BigDecimal("592.10")),
            Map.entry("TSLA", new BigDecimal("348.60")),
            Map.entry("JPM", new BigDecimal("246.90")),
            Map.entry("V", new BigDecimal("312.40")),
            Map.entry("JNJ", new BigDecimal("154.20")),
            Map.entry("SHEL", new BigDecimal("2540.00")),
            Map.entry("AZN", new BigDecimal("10420.00")),
            Map.entry("HSBA", new BigDecimal("742.50")),
            Map.entry("ULVR", new BigDecimal("4580.00")),
            Map.entry("BP", new BigDecimal("398.40")),
            Map.entry("7203.T", new BigDecimal("2745.00")),
            Map.entry("6758.T", new BigDecimal("3180.00")),
            Map.entry("9984.T", new BigDecimal("9240.00")),
            Map.entry("8306.T", new BigDecimal("1842.00")),
            Map.entry("0700.HK", new BigDecimal("412.60")),
            Map.entry("9988.HK", new BigDecimal("86.40")),
            Map.entry("0005.HK", new BigDecimal("74.20")),
            Map.entry("SPY", new BigDecimal("602.40")),
            Map.entry("QQQ", new BigDecimal("514.80")),
            Map.entry("SP500", new BigDecimal("6032.40")),
            Map.entry("IXIC", new BigDecimal("19403.95")),
            Map.entry("DJI", new BigDecimal("44910.65")),
            Map.entry("FTSE100", new BigDecimal("8308.60")),
            Map.entry("N225", new BigDecimal("39091.17")),
            Map.entry("HSI", new BigDecimal("19550.29"))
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
            BigDecimal absoluteChange,
            BigDecimal dailyChangePct,
            long volume,
            BigDecimal heldQuantity,
            String countryCode,
            String currencyCode) {
        public MarketQuote(
                long instrumentId,
                String symbol,
                String name,
                String instrumentType,
                String exchangeCode,
                String sectorName,
                boolean tradable,
                BigDecimal currentPrice,
                BigDecimal previousClose,
                BigDecimal absoluteChange,
                BigDecimal dailyChangePct,
                long volume,
                BigDecimal heldQuantity) {
            this(instrumentId, symbol, name, instrumentType, exchangeCode, sectorName, tradable,
                    currentPrice, previousClose, absoluteChange, dailyChangePct, volume, heldQuantity,
                    "IN", "INR");
        }
    }

    public record MarketMovers(
            List<MarketQuote> gainers,
            List<MarketQuote> losers,
            List<MarketQuote> mostActive) {
    }

    public record OhlcCandle(
            String time,
            BigDecimal open,
            BigDecimal high,
            BigDecimal low,
            BigDecimal close,
            long volume,
            BigDecimal sma20,
            BigDecimal sma50,
            BigDecimal ema20) {
    }

    public record ChartInstrumentInfo(
            long id,
            String symbol,
            String name,
            String exchange,
            String sector,
            String type,
            boolean tradable) {
    }

    public record ChartLatestStats(
            BigDecimal open,
            BigDecimal high,
            BigDecimal low,
            BigDecimal close,
            BigDecimal prevClose,
            BigDecimal changeAbs,
            BigDecimal changePct,
            long volume) {
    }

    public record ChartDataResponse(
            boolean simulated,
            String dataLabel,
            ChartInstrumentInfo instrument,
            String timeframe,
            String availableStartDate,
            String availableEndDate,
            int barCount,
            int totalAvailableBars,
            String timeframeNote,
            ChartLatestStats latest,
            List<OhlcCandle> candles) {
    }

    private final TransactionManager txManager;
    private volatile com.wsc.ai.AiCompetitorService aiCompetitorService;

    public DemoMarketService(TransactionManager txManager) {
        this.txManager = Objects.requireNonNull(txManager, "txManager");
    }

    public void setAiCompetitorService(com.wsc.ai.AiCompetitorService aiCompetitorService) {
        this.aiCompetitorService = aiCompetitorService;
    }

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

        ensureBaselineSessionHistory(conn, pathId, baseDate);
        return new WorldPathInfo(pathId, baseDate);
    }

    public LocalDate advanceCareerDay(long userId) throws SQLException {
        return txManager.inTransaction(conn -> {
            long simId;
            long pathId;
            long accountId;
            LocalDate currentSimDate;
            String simSql = """
                    SELECT s.id, s.price_path_id, s.sim_date, ta.id AS account_id
                    FROM simulation s
                    JOIN trading_account ta ON ta.simulation_id = s.id AND ta.user_id = s.user_id AND ta.account_type = 'CAREER'
                    WHERE s.user_id = ? AND s.kind = 'CAREER' AND s.status = 'ACTIVE'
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
                    accountId = rs.getLong("account_id");
                }
            }

            LocalDate nextDate = nextWeekday(currentSimDate);
            ensureBarsForDate(conn, pathId, currentSimDate);
            ensureBarsForDate(conn, pathId, nextDate);

            // Snapshot current day valuation before stepping forward
            recordPortfolioSnapshot(conn, accountId, pathId, currentSimDate);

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

            if (aiCompetitorService != null) {
                aiCompetitorService.runDailyDecisions(conn, simId, pathId, nextDate);
            }
            recordPortfolioSnapshot(conn, accountId, pathId, nextDate);
            return nextDate;
        });
    }

    public List<MarketQuote> listMarketQuotes(long userId, String searchQuery, String typeFilter) throws SQLException {
        return listMarketQuotes(userId, searchQuery, typeFilter, "ALL", "symbol", "asc");
    }

    public List<MarketQuote> listMarketQuotes(
            long userId,
            String searchQuery,
            String typeFilter,
            String sectorFilter,
            String sortBy,
            String sortDir) throws SQLException {
        return listMarketQuotes(userId, MarketSessionService.MarketScope.INDIA, searchQuery, "ALL", typeFilter, sectorFilter, sortBy, sortDir);
    }

    public List<MarketQuote> listMarketQuotes(
            long userId,
            MarketSessionService.MarketScope scope,
            String searchQuery,
            String exchangeFilter,
            String typeFilter,
            String sectorFilter,
            String sortBy,
            String sortDir) throws SQLException {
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

            ensureBaselineSessionHistory(conn, pathId, simDate);
            ensureBarsForDate(conn, pathId, simDate);
            return queryQuotesInConnection(conn, pathId, simDate, accountId, scope, searchQuery, exchangeFilter, typeFilter, sectorFilter, sortBy, sortDir);
        });
    }

    public List<MarketQuote> listPublicMarketPreview(MarketSessionService.MarketScope scope) throws SQLException {
        return txManager.inTransaction(conn -> {
            WorldPathInfo world = ensureWorldPathAndBars(conn);
            LocalDate latestDate = resolveLatestPathDate(conn, world.pricePathId(), world.baseDate());
            ensureBarsForDate(conn, world.pricePathId(), latestDate);
            return queryQuotesInConnection(conn, world.pricePathId(), latestDate, -1L, scope, null, "ALL", "ALL", "ALL", "symbol", "asc");
        });
    }

    private LocalDate resolveLatestPathDate(Connection conn, long pathId, LocalDate fallbackDate) throws SQLException {
        String sql = "SELECT MAX(bar_date) AS max_d FROM price_path_bar WHERE price_path_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, pathId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    LocalDate d = rs.getObject("max_d", LocalDate.class);
                    if (d != null) {
                        return d;
                    }
                }
            }
        }
        return fallbackDate;
    }

    private List<MarketQuote> queryQuotesInConnection(
            Connection conn,
            long pathId,
            LocalDate simDate,
            long accountId,
            MarketSessionService.MarketScope scope,
            String searchQuery,
            String exchangeFilter,
            String typeFilter,
            String sectorFilter,
            String sortBy,
            String sortDir) throws SQLException {
            String sql = """
                    SELECT i.id, i.symbol, i.name, it.code AS type_code, ex.code AS exch_code,
                           i.country_code, i.currency_code,
                           COALESCE(sec.name, 'Index') AS sector_name, i.is_tradable,
                           cur.close_price AS cur_close, cur.volume AS cur_volume,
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
            String normalizedExch = exchangeFilter == null ? "" : exchangeFilter.trim().toUpperCase();
            String normalizedType = typeFilter == null ? "" : typeFilter.trim().toUpperCase();
            String normalizedSector = sectorFilter == null ? "" : sectorFilter.trim();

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
                        String exchCode = rs.getString("exch_code");
                        String countryCode = rs.getString("country_code");
                        String currencyCode = rs.getString("currency_code");
                        String sectorName = rs.getString("sector_name");

                        if (scope == MarketSessionService.MarketScope.INDIA && !"IN".equalsIgnoreCase(countryCode)) {
                            continue;
                        }
                        if (scope == MarketSessionService.MarketScope.GLOBAL && "IN".equalsIgnoreCase(countryCode)) {
                            continue;
                        }
                        if (!normalizedExch.isEmpty() && !"ALL".equals(normalizedExch)
                                && !exchCode.equalsIgnoreCase(normalizedExch)) {
                            continue;
                        }
                        if (!normalizedSearch.isEmpty()
                                && !symbol.toLowerCase().contains(normalizedSearch)
                                && !name.toLowerCase().contains(normalizedSearch)) {
                            continue;
                        }
                        if (!normalizedType.isEmpty() && !"ALL".equals(normalizedType)
                                && !typeCode.equalsIgnoreCase(normalizedType)) {
                            continue;
                        }
                        if (!normalizedSector.isEmpty() && !"ALL".equalsIgnoreCase(normalizedSector)
                                && !sectorName.equalsIgnoreCase(normalizedSector)) {
                            continue;
                        }

                        BigDecimal curClose = rs.getBigDecimal("cur_close").setScale(2, RoundingMode.HALF_UP);
                        BigDecimal rawPrev = rs.getBigDecimal("prev_close");
                        BigDecimal prevClose = rawPrev != null ? rawPrev.setScale(2, RoundingMode.HALF_UP) : curClose;
                        BigDecimal absChange = curClose.subtract(prevClose).setScale(2, RoundingMode.HALF_UP);
                        BigDecimal dailyChangePct = computeDailyChangePct(curClose, prevClose);
                        BigDecimal heldQty = rs.getBigDecimal("held_qty");

                        quotes.add(new MarketQuote(
                                rs.getLong("id"),
                                symbol,
                                name,
                                typeCode,
                                exchCode,
                                sectorName,
                                rs.getBoolean("is_tradable"),
                                curClose,
                                prevClose,
                                absChange,
                                dailyChangePct,
                                rs.getLong("cur_volume"),
                                heldQty,
                                countryCode,
                                currencyCode));
                    }
                }
            }

            sortQuotes(quotes, sortBy, sortDir);
            return quotes;
    }

    public List<String> listActiveSectors() throws SQLException {
        return txManager.inTransaction(conn -> {
            String sql = """
                    SELECT DISTINCT s.name
                    FROM sector s
                    JOIN instrument i ON i.sector_id = s.id
                    WHERE i.is_active = 1
                    ORDER BY s.name ASC
                    """;
            List<String> sectors = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    sectors.add(rs.getString(1));
                }
            }
            return sectors;
        });
    }

    public static MarketMovers computeMarketMovers(List<MarketQuote> allQuotes, int limit) {
        List<MarketQuote> tradable = allQuotes.stream()
                .filter(MarketQuote::tradable)
                .toList();

        List<MarketQuote> gainers = tradable.stream()
                .sorted(Comparator.comparing(MarketQuote::dailyChangePct).reversed()
                        .thenComparing(MarketQuote::symbol))
                .limit(limit)
                .toList();

        List<MarketQuote> losers = tradable.stream()
                .sorted(Comparator.comparing(MarketQuote::dailyChangePct)
                        .thenComparing(MarketQuote::symbol))
                .limit(limit)
                .toList();

        List<MarketQuote> mostActive = tradable.stream()
                .sorted(Comparator.comparingLong(MarketQuote::volume).reversed()
                        .thenComparing(MarketQuote::symbol))
                .limit(limit)
                .toList();

        return new MarketMovers(gainers, losers, mostActive);
    }

    public ChartDataResponse getChartData(long userId, long instrumentId, String rawTimeframe) throws SQLException {
        String timeframe = normalizeTimeframe(rawTimeframe);
        return txManager.inTransaction(conn -> {
            long pathId;
            LocalDate simDate;
            String simSql = """
                    SELECT price_path_id, sim_date
                    FROM simulation
                    WHERE user_id = ? AND kind = 'CAREER' AND status = 'ACTIVE'
                    """;
            try (PreparedStatement ps = conn.prepareStatement(simSql)) {
                ps.setLong(1, userId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        throw new IllegalStateException("Active career simulation not found.");
                    }
                    pathId = rs.getLong("price_path_id");
                    simDate = rs.getObject("sim_date", LocalDate.class);
                }
            }

            ensureBaselineSessionHistory(conn, pathId, simDate);
            ensureBarsForDate(conn, pathId, simDate);
            return loadChartResponseInConnection(conn, pathId, simDate, instrumentId, timeframe);
        });
    }

    public ChartDataResponse getPublicChartData(long instrumentId, String timeframe) throws SQLException {
        return txManager.inTransaction(conn -> {
            WorldPathInfo world = ensureWorldPathAndBars(conn);
            LocalDate latestDate = resolveLatestPathDate(conn, world.pricePathId(), world.baseDate());
            ensureBaselineSessionHistory(conn, world.pricePathId(), latestDate);
            return loadChartResponseInConnection(conn, world.pricePathId(), latestDate, instrumentId, timeframe);
        });
    }

    private ChartDataResponse loadChartResponseInConnection(
            Connection conn,
            long pathId,
            LocalDate simDate,
            long instrumentId,
            String timeframe) throws SQLException {
            ChartInstrumentInfo instInfo;
            String instSql = """
                    SELECT i.id, i.symbol, i.name, ex.code AS exch_code,
                           COALESCE(sec.name, 'Index') AS sector_name, it.code AS type_code, i.is_tradable
                    FROM instrument i
                    JOIN exchange ex ON ex.id = i.exchange_id
                    JOIN instrument_type it ON it.id = i.instrument_type_id
                    LEFT JOIN sector sec ON sec.id = i.sector_id
                    WHERE i.id = ? AND i.is_active = 1
                    """;
            try (PreparedStatement ps = conn.prepareStatement(instSql)) {
                ps.setLong(1, instrumentId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        return null;
                    }
                    instInfo = new ChartInstrumentInfo(
                            rs.getLong("id"),
                            rs.getString("symbol"),
                            rs.getString("name"),
                            rs.getString("exch_code"),
                            rs.getString("sector_name"),
                            rs.getString("type_code"),
                            rs.getBoolean("is_tradable"));
                }
            }

            String barsSql = """
                    SELECT bar_date, open_price, high_price, low_price, close_price, volume
                    FROM price_path_bar
                    WHERE price_path_id = ? AND instrument_id = ? AND bar_date <= ?
                    ORDER BY bar_date ASC
                    """;
            List<RawBar> rawBars = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement(barsSql)) {
                ps.setLong(1, pathId);
                ps.setLong(2, instrumentId);
                ps.setObject(3, simDate);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        rawBars.add(new RawBar(
                                rs.getObject("bar_date", LocalDate.class),
                                rs.getBigDecimal("open_price").setScale(2, RoundingMode.HALF_UP),
                                rs.getBigDecimal("high_price").setScale(2, RoundingMode.HALF_UP),
                                rs.getBigDecimal("low_price").setScale(2, RoundingMode.HALF_UP),
                                rs.getBigDecimal("close_price").setScale(2, RoundingMode.HALF_UP),
                                rs.getLong("volume")));
                    }
                }
            }

            return buildChartResponse(instInfo, timeframe, rawBars);
    }

    public static ChartDataResponse buildChartResponse(
            ChartInstrumentInfo instInfo,
            String timeframe,
            List<RawBar> rawBars) {
        if (rawBars.isEmpty()) {
            return new ChartDataResponse(
                    true,
                    "SIMULATED MARKET DATA",
                    instInfo,
                    timeframe,
                    null,
                    null,
                    0,
                    0,
                    "No simulated price bars available yet.",
                    new ChartLatestStats(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                            BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, 0L),
                    List.of());
        }

        List<OhlcCandle> allCandles = computeIndicators(rawBars);
        int requestedBars = switch (timeframe) {
            case "1D" -> 1;
            case "1W" -> 5;
            case "1M" -> 22;
            case "3M" -> 65;
            case "6M" -> 130;
            case "1Y" -> 252;
            default -> allCandles.size();
        };

        int fromIdx = Math.max(0, allCandles.size() - requestedBars);
        List<OhlcCandle> sliced = allCandles.subList(fromIdx, allCandles.size());

        RawBar last = rawBars.get(rawBars.size() - 1);
        RawBar prev = rawBars.size() >= 2 ? rawBars.get(rawBars.size() - 2) : last;
        BigDecimal changeAbs = last.close().subtract(prev.close()).setScale(2, RoundingMode.HALF_UP);
        BigDecimal changePct = computeDailyChangePct(last.close(), prev.close());

        String startDate = rawBars.get(0).date().toString();
        String endDate = last.date().toString();
        String note = allCandles.size() < requestedBars && !"ALL".equals(timeframe)
                ? "Showing all " + allCandles.size() + " available simulated sessions (" + startDate + " to " + endDate + ")."
                : "Simulated range: " + startDate + " to " + endDate + " (" + sliced.size() + " sessions).";

        return new ChartDataResponse(
                true,
                "SIMULATED MARKET DATA",
                instInfo,
                timeframe,
                startDate,
                endDate,
                sliced.size(),
                allCandles.size(),
                note,
                new ChartLatestStats(last.open(), last.high(), last.low(), last.close(), prev.close(),
                        changeAbs, changePct, last.volume()),
                sliced);
    }

    public record RawBar(LocalDate date, BigDecimal open, BigDecimal high, BigDecimal low, BigDecimal close, long volume) {
    }

    static List<OhlcCandle> computeIndicators(List<RawBar> bars) {
        List<OhlcCandle> result = new ArrayList<>(bars.size());
        BigDecimal ema20 = null;
        BigDecimal emaMultiplier = new BigDecimal("2").divide(new BigDecimal("21"), 6, RoundingMode.HALF_UP);
        BigDecimal oneMinusMult = BigDecimal.ONE.subtract(emaMultiplier);

        for (int i = 0; i < bars.size(); i++) {
            RawBar b = bars.get(i);
            BigDecimal sma20 = computeSma(bars, i, 20);
            BigDecimal sma50 = computeSma(bars, i, 50);

            if (i == 19) {
                ema20 = sma20;
            } else if (i > 19 && ema20 != null) {
                ema20 = b.close().multiply(emaMultiplier)
                        .add(ema20.multiply(oneMinusMult))
                        .setScale(2, RoundingMode.HALF_UP);
            }

            result.add(new OhlcCandle(
                    b.date().toString(),
                    b.open(),
                    b.high(),
                    b.low(),
                    b.close(),
                    b.volume(),
                    sma20,
                    sma50,
                    ema20));
        }
        return result;
    }

    private static BigDecimal computeSma(List<RawBar> bars, int idx, int period) {
        if (idx + 1 < period) {
            return null;
        }
        BigDecimal sum = BigDecimal.ZERO;
        for (int j = idx - period + 1; j <= idx; j++) {
            sum = sum.add(bars.get(j).close());
        }
        return sum.divide(BigDecimal.valueOf(period), 2, RoundingMode.HALF_UP);
    }

    private static String normalizeTimeframe(String raw) {
        if (raw == null) {
            return "1M";
        }
        return switch (raw.trim().toUpperCase()) {
            case "1D", "1W", "1M", "3M", "6M", "1Y", "ALL" -> raw.trim().toUpperCase();
            default -> "1M";
        };
    }

    private static void sortQuotes(List<MarketQuote> quotes, String sortBy, String sortDir) {
        boolean desc = "desc".equalsIgnoreCase(sortDir);
        String key = sortBy == null ? "symbol" : sortBy.trim().toLowerCase();
        Comparator<MarketQuote> cmp = switch (key) {
            case "price" -> Comparator.comparing(MarketQuote::currentPrice);
            case "change" -> Comparator.comparing(MarketQuote::dailyChangePct);
            case "volume" -> Comparator.comparingLong(MarketQuote::volume);
            default -> Comparator.comparing(MarketQuote::symbol);
        };
        if (desc) {
            cmp = cmp.reversed();
        }
        // Keep indices grouped neatly at the end when default symbol sort is active
        if ("symbol".equals(key) && !desc) {
            cmp = Comparator.comparing(MarketQuote::tradable).reversed().thenComparing(cmp);
        }
        quotes.sort(cmp);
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

    private void ensureBaselineSessionHistory(Connection conn, long pathId, LocalDate targetDate) throws SQLException {
        List<LocalDate> dates = new ArrayList<>(INITIAL_SIM_SESSIONS);
        LocalDate cursor = targetDate;
        for (int i = 0; i < INITIAL_SIM_SESSIONS; i++) {
            dates.add(cursor);
            cursor = previousWeekday(cursor);
        }
        Collections.reverse(dates);

        int activeCount = countActiveInstruments(conn);
        String checkSql = "SELECT COUNT(DISTINCT bar_date) FROM price_path_bar WHERE price_path_id = ? AND bar_date <= ?";
        try (PreparedStatement ps = conn.prepareStatement(checkSql)) {
            ps.setLong(1, pathId);
            ps.setObject(2, targetDate);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next() && rs.getInt(1) >= INITIAL_SIM_SESSIONS) {
                    // Still ensure any newly added instruments (e.g. expanded seed) have bars for targetDate and prev
                    ensureBarsForDate(conn, pathId, previousWeekday(targetDate), activeCount);
                    ensureBarsForDate(conn, pathId, targetDate, activeCount);
                    return;
                }
            }
        }

        for (LocalDate d : dates) {
            ensureBarsForDate(conn, pathId, d, activeCount);
        }
    }

    private void ensureBarsForDate(Connection conn, long pathId, LocalDate barDate) throws SQLException {
        ensureBarsForDate(conn, pathId, barDate, countActiveInstruments(conn));
    }

    private void ensureBarsForDate(Connection conn, long pathId, LocalDate barDate, int activeCount) throws SQLException {
        String countSql = "SELECT COUNT(*) FROM price_path_bar WHERE price_path_id = ? AND bar_date = ?";
        try (PreparedStatement ps = conn.prepareStatement(countSql)) {
            ps.setLong(1, pathId);
            ps.setObject(2, barDate);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next() && rs.getInt(1) >= activeCount) {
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
                  AND NOT EXISTS (
                      SELECT 1 FROM price_path_bar cur
                      WHERE cur.price_path_id = ? AND cur.instrument_id = i.id AND cur.bar_date = ?
                  )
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
            sel.setLong(3, pathId);
            sel.setObject(4, barDate);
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

    private static int countActiveInstruments(Connection conn) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("SELECT COUNT(*) FROM instrument WHERE is_active = 1");
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        }
    }

    private static void recordPortfolioSnapshot(Connection conn, long accountId, long pathId, LocalDate simDate)
            throws SQLException {
        String sql = """
                INSERT IGNORE INTO portfolio_snapshot
                  (trading_account_id, sim_date, valuation_currency, cash_balance, holdings_value, net_worth, realized_pnl, unrealized_pnl)
                SELECT w.trading_account_id,
                       ?,
                       'INR',
                       w.available_balance,
                       COALESCE(SUM(h.quantity * b.close_price), 0.0000),
                       w.available_balance + COALESCE(SUM(h.quantity * b.close_price), 0.0000),
                       COALESCE(SUM(h.realized_pnl), 0.0000),
                       COALESCE(SUM(h.quantity * b.close_price) - SUM(h.cost_basis_total), 0.0000)
                FROM wallet w
                LEFT JOIN holding h ON h.trading_account_id = w.trading_account_id AND h.quantity > 0
                LEFT JOIN price_path_bar b ON b.price_path_id = ? AND b.instrument_id = h.instrument_id AND b.bar_date = ?
                WHERE w.trading_account_id = ? AND w.currency_code = 'INR'
                GROUP BY w.trading_account_id, w.available_balance
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setObject(1, simDate);
            ps.setLong(2, pathId);
            ps.setObject(3, simDate);
            ps.setLong(4, accountId);
            ps.executeUpdate();
        }
    }

    private record OhlcBar(BigDecimal open, BigDecimal high, BigDecimal low, BigDecimal close, long volume) {
    }

    private static OhlcBar generateDeterministicBar(long instId, String symbol, LocalDate date, BigDecimal anchor) {
        long seed = WORLD_SEED ^ (instId * 31L) ^ date.toEpochDay() ^ (symbol.hashCode() * 17L);
        Random rng = new Random(seed);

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

        long volume = 50_000L + Math.abs(rng.nextInt(1_950_000));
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

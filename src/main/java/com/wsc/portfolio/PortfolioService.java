package com.wsc.portfolio;

import com.wsc.career.CareerService;
import com.wsc.common.tx.TransactionManager;
import com.wsc.fx.FxService;
import com.wsc.market.DemoMarketService;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Computes career portfolio holdings, valuation, daily &amp; unrealized/realized P&amp;L, allocation slices,
 * snapshots, orders, and achievements strictly in Java BigDecimal arithmetic.
 */
public class PortfolioService {

    public record HoldingView(
            long instrumentId,
            String symbol,
            String name,
            String exchangeCode,
            BigDecimal quantity,
            BigDecimal avgBuyPrice,
            BigDecimal currentPrice,
            BigDecimal dailyChangePct,
            BigDecimal dailyPnl,
            BigDecimal investedCost,
            BigDecimal currentValue,
            BigDecimal unrealizedPnl,
            BigDecimal unrealizedPnlPct,
            BigDecimal realizedPnl,
            String currencyCode,
            String sectorName) {
    }

    public record RiskMetrics(
            BigDecimal cumulativeReturnPct,
            BigDecimal maxDrawdownPct,
            BigDecimal annualizedVolatilityPct,
            BigDecimal sharpeRatio,
            String assumptionNote) {
    }

    public record AllocationSlice(String symbol, BigDecimal value, BigDecimal weightPct) {
    }

    public record SnapshotPoint(LocalDate simDate, BigDecimal netWorth, BigDecimal cashBalance, BigDecimal holdingsValue) {
    }

    public record OrderView(
            long orderId,
            String symbol,
            String side,
            String orderType,
            BigDecimal quantity,
            BigDecimal avgFillPrice,
            BigDecimal feeTotal,
            String status,
            String rejectionReason,
            LocalDate simDate) {
    }

    public record RecentTradeView(
            long tradeId,
            String symbol,
            String side,
            BigDecimal quantity,
            BigDecimal price,
            BigDecimal feeAmount,
            BigDecimal netCashEffect,
            BigDecimal realizedPnl,
            LocalDate simDate) {
    }

    public record AchievementView(String code, String name, String description, int xpReward, boolean unlocked) {
    }

    public record PortfolioSummary(
            CareerService.CareerSummary career,
            BigDecimal availableCash,
            BigDecimal investedValue,
            BigDecimal holdingsValue,
            BigDecimal totalPortfolioValue,
            BigDecimal dailyPnl,
            BigDecimal unrealizedPnl,
            BigDecimal realizedPnl,
            List<HoldingView> holdings,
            List<AllocationSlice> allocations,
            List<AllocationSlice> sectorAllocations,
            List<AllocationSlice> currencyExposures,
            RiskMetrics riskMetrics,
            List<SnapshotPoint> snapshots,
            List<RecentTradeView> recentTrades) {
    }

    private final TransactionManager txManager;
    private final CareerService careerService;
    private final FxService fxService;

    public PortfolioService(TransactionManager txManager, CareerService careerService) {
        this(txManager, careerService, new FxService(Objects.requireNonNull(txManager, "txManager")));
    }

    public PortfolioService(TransactionManager txManager, CareerService careerService, FxService fxService) {
        this.txManager = Objects.requireNonNull(txManager, "txManager");
        this.careerService = Objects.requireNonNull(careerService, "careerService");
        this.fxService = Objects.requireNonNull(fxService, "fxService");
    }

    public Optional<PortfolioSummary> getPortfolioSummary(long userId) throws SQLException {
        Optional<CareerService.CareerSummary> maybeCareer = careerService.findCareerForUser(userId);
        if (maybeCareer.isEmpty()) {
            return Optional.empty();
        }
        CareerService.CareerSummary career = maybeCareer.get();

        return Optional.of(txManager.inTransaction(conn -> {
            List<HoldingView> holdings = loadHoldings(conn, career.tradingAccountId(), career.simulationId(), career.simDate(), fxService);
            List<RecentTradeView> recentTrades = loadRecentTrades(conn, career.tradingAccountId(), 25);
            List<SnapshotPoint> snapshots = loadSnapshots(conn, career.tradingAccountId());

            BigDecimal investedTotal = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            BigDecimal holdingsTotal = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            BigDecimal dailyPnlTotal = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            BigDecimal unrealizedTotal = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            BigDecimal realizedTotal = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

            for (HoldingView h : holdings) {
                investedTotal = investedTotal.add(h.investedCost());
                holdingsTotal = holdingsTotal.add(h.currentValue());
                dailyPnlTotal = dailyPnlTotal.add(h.dailyPnl());
                unrealizedTotal = unrealizedTotal.add(h.unrealizedPnl());
                realizedTotal = realizedTotal.add(h.realizedPnl());
            }

            List<AllocationSlice> allocations = new ArrayList<>();
            Map<String, BigDecimal> sectorMap = new LinkedHashMap<>();
            Map<String, BigDecimal> ccyMap = new LinkedHashMap<>();
            BigDecimal cash = career.availableCash().setScale(2, RoundingMode.HALF_UP);
            BigDecimal totalValue = cash.add(holdingsTotal).setScale(2, RoundingMode.HALF_UP);
            ccyMap.put("INR", cash);

            if (holdingsTotal.compareTo(BigDecimal.ZERO) > 0) {
                for (HoldingView h : holdings) {
                    if (h.quantity().compareTo(BigDecimal.ZERO) > 0 && h.currentValue().compareTo(BigDecimal.ZERO) > 0) {
                        BigDecimal weight = h.currentValue()
                                .multiply(new BigDecimal("100"))
                                .divide(holdingsTotal, 2, RoundingMode.HALF_UP);
                        allocations.add(new AllocationSlice(h.symbol(), h.currentValue(), weight));
                        sectorMap.merge(h.sectorName(), h.currentValue(), BigDecimal::add);
                        ccyMap.merge(h.currencyCode(), h.currentValue(), BigDecimal::add);
                    }
                }
            }

            List<AllocationSlice> sectorAllocations = toSlices(sectorMap, holdingsTotal);
            List<AllocationSlice> currencyExposures = toSlices(ccyMap, totalValue);
            RiskMetrics riskMetrics = computeRiskMetrics(career.startingBalance(), totalValue, snapshots);

            return new PortfolioSummary(
                    career,
                    cash,
                    investedTotal,
                    holdingsTotal,
                    totalValue,
                    dailyPnlTotal,
                    unrealizedTotal,
                    realizedTotal,
                    holdings,
                    allocations,
                    sectorAllocations,
                    currencyExposures,
                    riskMetrics,
                    snapshots,
                    recentTrades);
        }));
    }

    public List<OrderView> listOrders(long userId) throws SQLException {
        Optional<CareerService.CareerSummary> maybeCareer = careerService.findCareerForUser(userId);
        if (maybeCareer.isEmpty()) {
            return List.of();
        }
        long accountId = maybeCareer.get().tradingAccountId();
        return txManager.inTransaction(conn -> {
            String sql = """
                    SELECT o.id, i.symbol, o.side, o.order_type, o.quantity,
                           o.avg_fill_price, o.fee_total, o.status, o.rejection_reason, o.sim_date
                    FROM trade_order o
                    JOIN instrument i ON i.id = o.instrument_id
                    WHERE o.trading_account_id = ?
                    ORDER BY o.id DESC
                    LIMIT 50
                    """;
            List<OrderView> orders = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setLong(1, accountId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        BigDecimal avgFill = rs.getBigDecimal("avg_fill_price");
                        BigDecimal fee = rs.getBigDecimal("fee_total");
                        orders.add(new OrderView(
                                rs.getLong("id"),
                                rs.getString("symbol"),
                                rs.getString("side"),
                                rs.getString("order_type"),
                                rs.getBigDecimal("quantity"),
                                avgFill != null ? avgFill.setScale(2, RoundingMode.HALF_UP) : null,
                                fee != null ? fee.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                                rs.getString("status"),
                                rs.getString("rejection_reason"),
                                rs.getObject("sim_date", LocalDate.class)));
                    }
                }
            }
            return orders;
        });
    }

    public List<RecentTradeView> listTrades(long userId, int limit) throws SQLException {
        Optional<CareerService.CareerSummary> maybeCareer = careerService.findCareerForUser(userId);
        if (maybeCareer.isEmpty()) {
            return List.of();
        }
        long accountId = maybeCareer.get().tradingAccountId();
        return txManager.inTransaction(conn -> loadRecentTrades(conn, accountId, limit));
    }

    public List<AchievementView> listAchievements(long careerId) throws SQLException {
        return txManager.inTransaction(conn -> {
            String sql = """
                    SELECT a.code, a.name, a.description, a.xp_reward,
                           (ca.achievement_id IS NOT NULL) AS unlocked
                    FROM achievement a
                    LEFT JOIN career_achievement ca
                      ON ca.achievement_id = a.id AND ca.career_id = ?
                    ORDER BY unlocked DESC, a.xp_reward ASC
                    """;
            List<AchievementView> list = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setLong(1, careerId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        list.add(new AchievementView(
                                rs.getString("code"),
                                rs.getString("name"),
                                rs.getString("description"),
                                rs.getInt("xp_reward"),
                                rs.getBoolean("unlocked")));
                    }
                }
            }
            return list;
        });
    }

    private static List<AllocationSlice> toSlices(Map<String, BigDecimal> map, BigDecimal denom) {
        List<AllocationSlice> list = new ArrayList<>();
        if (denom == null || denom.compareTo(BigDecimal.ZERO) <= 0) {
            return list;
        }
        for (Map.Entry<String, BigDecimal> e : map.entrySet()) {
            BigDecimal val = e.getValue().setScale(2, RoundingMode.HALF_UP);
            BigDecimal wt = val.multiply(new BigDecimal("100")).divide(denom, 2, RoundingMode.HALF_UP);
            list.add(new AllocationSlice(e.getKey(), val, wt));
        }
        return list;
    }

    public static RiskMetrics computeRiskMetrics(
            BigDecimal startingCapital,
            BigDecimal currentTotalValue,
            List<SnapshotPoint> snapshots) {
        BigDecimal cumRet = (startingCapital != null && startingCapital.compareTo(BigDecimal.ZERO) > 0)
                ? currentTotalValue.subtract(startingCapital)
                        .multiply(new BigDecimal("100"))
                        .divide(startingCapital, 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        if (snapshots == null || snapshots.size() < 2) {
            return new RiskMetrics(
                    cumRet,
                    BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                    null,
                    null,
                    "Advance at least 2 simulated sessions to compute historical volatility and Sharpe ratio.");
        }

        double peak = snapshots.get(0).netWorth().doubleValue();
        double maxDd = 0.0;
        List<Double> dailyRets = new ArrayList<>();
        for (int i = 0; i < snapshots.size(); i++) {
            double nw = snapshots.get(i).netWorth().doubleValue();
            if (nw > peak) {
                peak = nw;
            }
            if (peak > 0) {
                double dd = ((peak - nw) / peak) * 100.0;
                if (dd > maxDd) {
                    maxDd = dd;
                }
            }
            if (i > 0) {
                double prev = snapshots.get(i - 1).netWorth().doubleValue();
                if (prev > 0) {
                    dailyRets.add((nw - prev) / prev);
                }
            }
        }

        if (dailyRets.size() < 2) {
            return new RiskMetrics(
                    cumRet,
                    BigDecimal.valueOf(maxDd).setScale(2, RoundingMode.HALF_UP),
                    null,
                    null,
                    "Need at least 3 daily snapshots for annualized volatility and Sharpe ratio.");
        }

        double mean = dailyRets.stream().mapToDouble(Double::doubleValue).average().orElse(0.0);
        double var = 0.0;
        for (double r : dailyRets) {
            double d = r - mean;
            var += d * d;
        }
        double dailyStd = Math.sqrt(var / (dailyRets.size() - 1));
        double annVolPct = dailyStd * Math.sqrt(252.0) * 100.0;
        double annRet = mean * 252.0;
        double rf = 0.065; // 6.5% annualized risk-free benchmark assumption
        BigDecimal sharpe = annVolPct > 1e-6
                ? BigDecimal.valueOf((annRet - rf) / (annVolPct / 100.0)).setScale(2, RoundingMode.HALF_UP)
                : null;

        return new RiskMetrics(
                cumRet,
                BigDecimal.valueOf(maxDd).setScale(2, RoundingMode.HALF_UP),
                BigDecimal.valueOf(annVolPct).setScale(2, RoundingMode.HALF_UP),
                sharpe,
                "Annualized (252 trading days) using stored daily portfolio snapshots; risk-free rate = 6.5% p.a.");
    }

    private static List<HoldingView> loadHoldings(
            Connection conn,
            long accountId,
            long simulationId,
            LocalDate simDate,
            FxService fxService)
            throws SQLException {
        String sql = """
                SELECT i.id AS instrument_id, i.symbol, i.name, ex.code AS exchange_code,
                       i.currency_code, COALESCE(sec.name, 'Other') AS sector_name,
                       h.quantity, h.cost_basis_total, h.realized_pnl,
                       COALESCE(b.close_price, 0.0000) AS close_price,
                       COALESCE(prev.close_price, b.close_price, 0.0000) AS prev_close
                FROM holding h
                JOIN instrument i ON i.id = h.instrument_id
                JOIN exchange ex ON ex.id = i.exchange_id
                LEFT JOIN sector sec ON sec.id = i.sector_id
                JOIN simulation s ON s.id = ?
                LEFT JOIN price_path_bar b
                  ON b.price_path_id = s.price_path_id AND b.instrument_id = i.id AND b.bar_date = s.sim_date
                LEFT JOIN price_path_bar prev
                  ON prev.price_path_id = s.price_path_id AND prev.instrument_id = i.id AND prev.bar_date = (
                      SELECT MAX(p2.bar_date)
                      FROM price_path_bar p2
                      WHERE p2.price_path_id = s.price_path_id AND p2.instrument_id = i.id AND p2.bar_date < s.sim_date
                  )
                WHERE h.trading_account_id = ?
                ORDER BY (h.quantity > 0) DESC, i.symbol ASC
                """;
        List<HoldingView> list = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, simulationId);
            ps.setLong(2, accountId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    BigDecimal qty = rs.getBigDecimal("quantity");
                    BigDecimal costBasis = rs.getBigDecimal("cost_basis_total").setScale(2, RoundingMode.HALF_UP);
                    BigDecimal realized = rs.getBigDecimal("realized_pnl").setScale(2, RoundingMode.HALF_UP);
                    String ccy = rs.getString("currency_code");
                    String sector = rs.getString("sector_name");

                    BigDecimal fxRate = "INR".equalsIgnoreCase(ccy)
                            ? BigDecimal.ONE
                            : fxService.getRateInConnection(conn, ccy, "INR", simDate).rate();

                    BigDecimal curPrice = rs.getBigDecimal("close_price").multiply(fxRate).setScale(2, RoundingMode.HALF_UP);
                    BigDecimal prevPrice = rs.getBigDecimal("prev_close").multiply(fxRate).setScale(2, RoundingMode.HALF_UP);

                    if (qty.compareTo(BigDecimal.ZERO) <= 0 && realized.compareTo(BigDecimal.ZERO) == 0) {
                        continue;
                    }

                    BigDecimal avgBuy = qty.compareTo(BigDecimal.ZERO) > 0
                            ? costBasis.divide(qty, 2, RoundingMode.HALF_UP)
                            : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
                    BigDecimal currentVal = curPrice.multiply(qty).setScale(2, RoundingMode.HALF_UP);
                    BigDecimal dailyPct = DemoMarketService.computeDailyChangePct(curPrice, prevPrice);
                    BigDecimal dailyPnl = curPrice.subtract(prevPrice).multiply(qty).setScale(2, RoundingMode.HALF_UP);
                    BigDecimal unrealized = currentVal.subtract(costBasis).setScale(2, RoundingMode.HALF_UP);
                    BigDecimal unrealizedPct = costBasis.compareTo(BigDecimal.ZERO) > 0
                            ? unrealized.multiply(new BigDecimal("100")).divide(costBasis, 2, RoundingMode.HALF_UP)
                            : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

                    list.add(new HoldingView(
                            rs.getLong("instrument_id"),
                            rs.getString("symbol"),
                            rs.getString("name"),
                            rs.getString("exchange_code"),
                            qty.stripTrailingZeros().scale() < 0 ? qty.setScale(0, RoundingMode.UNNECESSARY) : qty,
                            avgBuy,
                            curPrice,
                            dailyPct,
                            dailyPnl,
                            costBasis,
                            currentVal,
                            unrealized,
                            unrealizedPct,
                            realized,
                            ccy,
                            sector));
                }
            }
        }
        return list;
    }

    private static List<SnapshotPoint> loadSnapshots(Connection conn, long accountId) throws SQLException {
        String sql = """
                SELECT sim_date, net_worth, cash_balance, holdings_value
                FROM portfolio_snapshot
                WHERE trading_account_id = ?
                ORDER BY sim_date ASC
                LIMIT 90
                """;
        List<SnapshotPoint> list = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, accountId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new SnapshotPoint(
                            rs.getObject("sim_date", LocalDate.class),
                            rs.getBigDecimal("net_worth").setScale(2, RoundingMode.HALF_UP),
                            rs.getBigDecimal("cash_balance").setScale(2, RoundingMode.HALF_UP),
                            rs.getBigDecimal("holdings_value").setScale(2, RoundingMode.HALF_UP)));
                }
            }
        }
        return list;
    }

    private static List<RecentTradeView> loadRecentTrades(Connection conn, long accountId, int limit)
            throws SQLException {
        String sql = """
                SELECT t.id, i.symbol, t.side, t.quantity, t.price, t.fee_amount,
                       t.net_cash_effect, t.realized_pnl, t.sim_date
                FROM trade t
                JOIN instrument i ON i.id = t.instrument_id
                WHERE t.trading_account_id = ?
                ORDER BY t.id DESC
                LIMIT ?
                """;
        List<RecentTradeView> list = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, accountId);
            ps.setInt(2, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    BigDecimal realized = rs.getBigDecimal("realized_pnl");
                    list.add(new RecentTradeView(
                            rs.getLong("id"),
                            rs.getString("symbol"),
                            rs.getString("side"),
                            rs.getBigDecimal("quantity"),
                            rs.getBigDecimal("price").setScale(2, RoundingMode.HALF_UP),
                            rs.getBigDecimal("fee_amount").setScale(2, RoundingMode.HALF_UP),
                            rs.getBigDecimal("net_cash_effect").setScale(2, RoundingMode.HALF_UP),
                            realized != null ? realized.setScale(2, RoundingMode.HALF_UP) : null,
                            rs.getObject("sim_date", LocalDate.class)));
                }
            }
        }
        return list;
    }
}

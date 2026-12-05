package com.wsc.portfolio;

import com.wsc.career.CareerService;
import com.wsc.common.tx.TransactionManager;
import com.wsc.market.DemoMarketService;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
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
            BigDecimal realizedPnl) {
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
            List<SnapshotPoint> snapshots,
            List<RecentTradeView> recentTrades) {
    }

    private final TransactionManager txManager;
    private final CareerService careerService;

    public PortfolioService(TransactionManager txManager, CareerService careerService) {
        this.txManager = Objects.requireNonNull(txManager, "txManager");
        this.careerService = Objects.requireNonNull(careerService, "careerService");
    }

    public Optional<PortfolioSummary> getPortfolioSummary(long userId) throws SQLException {
        Optional<CareerService.CareerSummary> maybeCareer = careerService.findCareerForUser(userId);
        if (maybeCareer.isEmpty()) {
            return Optional.empty();
        }
        CareerService.CareerSummary career = maybeCareer.get();

        return Optional.of(txManager.inTransaction(conn -> {
            List<HoldingView> holdings = loadHoldings(conn, career.tradingAccountId(), career.simulationId());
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
            if (holdingsTotal.compareTo(BigDecimal.ZERO) > 0) {
                for (HoldingView h : holdings) {
                    if (h.quantity().compareTo(BigDecimal.ZERO) > 0 && h.currentValue().compareTo(BigDecimal.ZERO) > 0) {
                        BigDecimal weight = h.currentValue()
                                .multiply(new BigDecimal("100"))
                                .divide(holdingsTotal, 2, RoundingMode.HALF_UP);
                        allocations.add(new AllocationSlice(h.symbol(), h.currentValue(), weight));
                    }
                }
            }

            BigDecimal cash = career.availableCash().setScale(2, RoundingMode.HALF_UP);
            BigDecimal totalValue = cash.add(holdingsTotal).setScale(2, RoundingMode.HALF_UP);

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

    private static List<HoldingView> loadHoldings(Connection conn, long accountId, long simulationId)
            throws SQLException {
        String sql = """
                SELECT i.id AS instrument_id, i.symbol, i.name, ex.code AS exchange_code,
                       h.quantity, h.cost_basis_total, h.realized_pnl,
                       COALESCE(b.close_price, 0.0000) AS close_price,
                       COALESCE(prev.close_price, b.close_price, 0.0000) AS prev_close
                FROM holding h
                JOIN instrument i ON i.id = h.instrument_id
                JOIN exchange ex ON ex.id = i.exchange_id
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
                    BigDecimal curPrice = rs.getBigDecimal("close_price").setScale(2, RoundingMode.HALF_UP);
                    BigDecimal prevPrice = rs.getBigDecimal("prev_close").setScale(2, RoundingMode.HALF_UP);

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
                            realized));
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

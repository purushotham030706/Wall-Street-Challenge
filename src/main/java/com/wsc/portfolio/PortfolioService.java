package com.wsc.portfolio;

import com.wsc.career.CareerService;
import com.wsc.common.tx.TransactionManager;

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
 * Computes career portfolio holdings, valuation, unrealized/realized P&amp;L, and recent trade/ledger history
 * strictly in Java BigDecimal arithmetic.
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
            BigDecimal investedCost,
            BigDecimal currentValue,
            BigDecimal unrealizedPnl,
            BigDecimal unrealizedPnlPct,
            BigDecimal realizedPnl) {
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

    public record PortfolioSummary(
            CareerService.CareerSummary career,
            BigDecimal availableCash,
            BigDecimal investedValue,
            BigDecimal holdingsValue,
            BigDecimal totalPortfolioValue,
            BigDecimal unrealizedPnl,
            BigDecimal realizedPnl,
            List<HoldingView> holdings,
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
            List<RecentTradeView> recentTrades = loadRecentTrades(conn, career.tradingAccountId());

            BigDecimal investedTotal = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            BigDecimal holdingsTotal = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            BigDecimal unrealizedTotal = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            BigDecimal realizedTotal = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

            for (HoldingView h : holdings) {
                investedTotal = investedTotal.add(h.investedCost());
                holdingsTotal = holdingsTotal.add(h.currentValue());
                unrealizedTotal = unrealizedTotal.add(h.unrealizedPnl());
                realizedTotal = realizedTotal.add(h.realizedPnl());
            }

            BigDecimal cash = career.availableCash().setScale(2, RoundingMode.HALF_UP);
            BigDecimal totalValue = cash.add(holdingsTotal).setScale(2, RoundingMode.HALF_UP);

            return new PortfolioSummary(
                    career,
                    cash,
                    investedTotal,
                    holdingsTotal,
                    totalValue,
                    unrealizedTotal,
                    realizedTotal,
                    holdings,
                    recentTrades);
        }));
    }

    private static List<HoldingView> loadHoldings(Connection conn, long accountId, long simulationId)
            throws SQLException {
        String sql = """
                SELECT i.id AS instrument_id, i.symbol, i.name, ex.code AS exchange_code,
                       h.quantity, h.cost_basis_total, h.realized_pnl,
                       COALESCE(b.close_price, 0.0000) AS close_price
                FROM holding h
                JOIN instrument i ON i.id = h.instrument_id
                JOIN exchange ex ON ex.id = i.exchange_id
                JOIN simulation s ON s.id = ?
                LEFT JOIN price_path_bar b
                  ON b.price_path_id = s.price_path_id AND b.instrument_id = i.id AND b.bar_date = s.sim_date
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

                    if (qty.compareTo(BigDecimal.ZERO) <= 0 && realized.compareTo(BigDecimal.ZERO) == 0) {
                        continue;
                    }

                    BigDecimal avgBuy = qty.compareTo(BigDecimal.ZERO) > 0
                            ? costBasis.divide(qty, 2, RoundingMode.HALF_UP)
                            : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
                    BigDecimal currentVal = curPrice.multiply(qty).setScale(2, RoundingMode.HALF_UP);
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

    private static List<RecentTradeView> loadRecentTrades(Connection conn, long accountId) throws SQLException {
        String sql = """
                SELECT t.id, i.symbol, t.side, t.quantity, t.price, t.fee_amount,
                       t.net_cash_effect, t.realized_pnl, t.sim_date
                FROM trade t
                JOIN instrument i ON i.id = t.instrument_id
                WHERE t.trading_account_id = ?
                ORDER BY t.id DESC
                LIMIT 20
                """;
        List<RecentTradeView> list = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, accountId);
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

package com.wsc.trading;

import com.wsc.common.money.MoneyMath;
import com.wsc.common.tx.TransactionManager;
import com.wsc.fx.FxService;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.LocalDate;
import java.util.Objects;

/**
 * Atomic trade execution enforcing:
 * - Single DB transaction covering order, trade, wallet, holding, and ledger
 * - trade.net_cash_effect = complete cash movement including fees
 * - Exactly one wallet_ledger entry per trade fill (TRADE_BUY or TRADE_SELL)
 * - Ownership verification derived from userId + simulationKind (never client accountId)
 */
public final class TradeExecutionService {

    public record TradeRequest(
            long userId,
            String simulationKind,
            long instrumentId,
            String side,
            BigDecimal quantity,
            String clientRequestId,
            BigDecimal feeRate,
            BigDecimal feeMinAmount,
            int slippageBps) {
    }

    public record ExecutionResult(
            long orderId,
            Long tradeId,
            String status,
            String rejectionReason,
            BigDecimal fillPrice,
            BigDecimal grossAmount,
            BigDecimal feeAmount,
            BigDecimal netCashEffect,
            BigDecimal walletBalanceAfter) {
    }

    private final TransactionManager txManager;
    private final FxService fxService;

    public TradeExecutionService(TransactionManager txManager) {
        this(txManager, new FxService(Objects.requireNonNull(txManager, "txManager")));
    }

    public TradeExecutionService(TransactionManager txManager, FxService fxService) {
        this.txManager = Objects.requireNonNull(txManager, "txManager");
        this.fxService = Objects.requireNonNull(fxService, "fxService");
    }

    public ExecutionResult executePlayerMarketOrder(TradeRequest req) throws SQLException {
        Objects.requireNonNull(req, "req");
        if (!"CAREER".equals(req.simulationKind()) && !"PRACTICE".equals(req.simulationKind())) {
            throw new IllegalArgumentException("Unsupported simulationKind: " + req.simulationKind());
        }
        if (!"BUY".equals(req.side()) && !"SELL".equals(req.side())) {
            throw new IllegalArgumentException("Unsupported side: " + req.side());
        }
        if (req.quantity() == null || req.quantity().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("quantity must be > 0");
        }
        return txManager.inTransaction(conn -> executeInConnection(conn, req));
    }

    public ExecutionResult executeInConnection(Connection conn, TradeRequest req) throws SQLException {
        // Fixed lock order: simulation -> trading_account -> wallet -> holding
        long simId;
        long pricePathId;
        LocalDate simDate;
        String simSql = """
                SELECT id, price_path_id, sim_date
                FROM simulation
                WHERE user_id = ? AND kind = ? AND status = 'ACTIVE'
                FOR UPDATE
                """;
        try (PreparedStatement ps = conn.prepareStatement(simSql)) {
            ps.setLong(1, req.userId());
            ps.setString(2, req.simulationKind());
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new IllegalStateException("Active simulation not found for user and kind");
                }
                simId = rs.getLong("id");
                pricePathId = rs.getLong("price_path_id");
                simDate = rs.getObject("sim_date", LocalDate.class);
            }
        }

        long accountId;
        String acctSql = """
                SELECT id, base_currency
                FROM trading_account
                WHERE simulation_id = ? AND user_id = ? AND account_type = ? AND status = 'ACTIVE'
                FOR UPDATE
                """;
        String baseCurrency;
        try (PreparedStatement ps = conn.prepareStatement(acctSql)) {
            ps.setLong(1, simId);
            ps.setLong(2, req.userId());
            ps.setString(3, req.simulationKind());
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new IllegalStateException("Active player trading_account not found");
                }
                accountId = rs.getLong("id");
                baseCurrency = rs.getString("base_currency");
            }
        }

        return executeForAccountInConnection(conn, accountId, baseCurrency, pricePathId, simDate, req);
    }

    public ExecutionResult executeForAccountInConnection(
            Connection conn,
            long accountId,
            String baseCurrency,
            long pricePathId,
            LocalDate simDate,
            TradeRequest req) throws SQLException {
        // Check idempotency
        String dupSql = "SELECT id, status, rejection_reason, avg_fill_price, fee_total FROM trade_order WHERE trading_account_id = ? AND client_request_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(dupSql)) {
            ps.setLong(1, accountId);
            ps.setString(2, req.clientRequestId());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return new ExecutionResult(
                            rs.getLong("id"),
                            null,
                            rs.getString("status"),
                            rs.getString("rejection_reason"),
                            rs.getBigDecimal("avg_fill_price"),
                            null,
                            rs.getBigDecimal("fee_total"),
                            null,
                            null);
                }
            }
        }

        long orderId = insertPendingOrder(conn, accountId, req, simDate);

        // Lock wallet in baseCurrency (INR)
        long walletId;
        BigDecimal availableBalance;
        String walletSql = """
                SELECT id, available_balance
                FROM wallet
                WHERE trading_account_id = ? AND currency_code = ?
                FOR UPDATE
                """;
        try (PreparedStatement ps = conn.prepareStatement(walletSql)) {
            ps.setLong(1, accountId);
            ps.setString(2, baseCurrency);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new IllegalStateException("Wallet missing for account " + accountId);
                }
                walletId = rs.getLong("id");
                availableBalance = rs.getBigDecimal("available_balance");
            }
        }

        BigDecimal closePrice = loadClosePrice(conn, pricePathId, req.instrumentId(), simDate);
        if (closePrice == null) {
            markOrderRejected(conn, orderId, "NO_PRICE_FOR_SESSION");
            return new ExecutionResult(orderId, null, "REJECTED", "NO_PRICE_FOR_SESSION",
                    null, null, BigDecimal.ZERO, null, availableBalance);
        }

        String instrumentCurrency = loadInstrumentCurrency(conn, req.instrumentId(), baseCurrency);
        BigDecimal fillPriceLocal = MoneyMath.executionPrice(closePrice, req.side(), req.slippageBps());
        BigDecimal grossLocal = MoneyMath.grossAmount(fillPriceLocal, req.quantity());

        BigDecimal fxRate = BigDecimal.ONE;
        BigDecimal fillPriceBase = fillPriceLocal;
        BigDecimal grossBase = grossLocal;
        boolean crossCurrency = !instrumentCurrency.equalsIgnoreCase(baseCurrency);
        if (crossCurrency) {
            FxService.FxQuote quote = fxService.getRateInConnection(conn, instrumentCurrency, baseCurrency, simDate);
            fxRate = quote.rate();
            fillPriceBase = FxService.convertAmount(fillPriceLocal, fxRate);
            grossBase = FxService.convertAmount(grossLocal, fxRate);
        }

        BigDecimal feeBase = MoneyMath.tradingFee(grossBase, req.feeRate(), req.feeMinAmount());
        BigDecimal netCashEffect = MoneyMath.netCashEffect(req.side(), grossBase, feeBase);
        BigDecimal balanceAfter = MoneyMath.scaleMoney(availableBalance.add(netCashEffect));

        BigDecimal realizedPnl = null;
        if ("BUY".equals(req.side())) {
            if (balanceAfter.compareTo(BigDecimal.ZERO) < 0) {
                markOrderRejected(conn, orderId, "INSUFFICIENT_FUNDS");
                return new ExecutionResult(orderId, null, "REJECTED", "INSUFFICIENT_FUNDS",
                        fillPriceBase, grossBase, feeBase, netCashEffect, availableBalance);
            }
            upsertBuyHolding(conn, accountId, req.instrumentId(), req.quantity(), netCashEffect.negate());
        } else {
            HoldingRow holding = lockHolding(conn, accountId, req.instrumentId());
            if (holding == null || holding.quantity().compareTo(req.quantity()) < 0) {
                markOrderRejected(conn, orderId, "INSUFFICIENT_HOLDINGS");
                return new ExecutionResult(orderId, null, "REJECTED", "INSUFFICIENT_HOLDINGS",
                        fillPriceBase, grossBase, feeBase, netCashEffect, availableBalance);
            }
            BigDecimal costRemoved = MoneyMath.costRemovedOnSell(holding.costBasisTotal(), holding.quantity(), req.quantity());
            realizedPnl = MoneyMath.realizedPnl(netCashEffect, costRemoved);
            updateSellHolding(conn, holding.id(), req.quantity(), costRemoved, realizedPnl);
        }

        if (crossCurrency) {
            insertFxConversion(conn, accountId, req.side(), baseCurrency, instrumentCurrency,
                    grossBase, grossLocal, fxRate, simDate);
        }

        updateWalletBalance(conn, walletId, balanceAfter);
        long tradeId = insertTrade(conn, orderId, accountId, req, fillPriceBase, grossBase, feeBase, netCashEffect, realizedPnl, baseCurrency, simDate);
        String entryType = "BUY".equals(req.side()) ? "TRADE_BUY" : "TRADE_SELL";
        String memo = crossCurrency
                ? req.side() + " fill (" + instrumentCurrency + "->" + baseCurrency + " @" + fxRate.stripTrailingZeros().toPlainString() + ")"
                : req.side() + " fill";
        insertSingleLedgerEntry(conn, walletId, entryType, netCashEffect, balanceAfter, tradeId, simDate, memo);
        markOrderFilled(conn, orderId, req.quantity(), fillPriceBase, feeBase);

        return new ExecutionResult(orderId, tradeId, "FILLED", null, fillPriceBase, grossBase, feeBase, netCashEffect, balanceAfter);
    }

    private static String loadInstrumentCurrency(Connection conn, long instrumentId, String fallback) throws SQLException {
        String sql = "SELECT currency_code FROM instrument WHERE id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, instrumentId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getString("currency_code") : fallback;
            }
        }
    }

    private static void insertFxConversion(
            Connection conn,
            long accountId,
            String side,
            String baseCurrency,
            String instrumentCurrency,
            BigDecimal baseAmount,
            BigDecimal localAmount,
            BigDecimal rate,
            LocalDate simDate) throws SQLException {
        String fromCcy = "BUY".equals(side) ? baseCurrency : instrumentCurrency;
        String toCcy = "BUY".equals(side) ? instrumentCurrency : baseCurrency;
        BigDecimal fromAmt = "BUY".equals(side) ? baseAmount : localAmount;
        BigDecimal toAmt = "BUY".equals(side) ? localAmount : baseAmount;
        BigDecimal effRate = "BUY".equals(side)
                ? BigDecimal.ONE.divide(rate, 8, java.math.RoundingMode.HALF_UP)
                : rate;
        String sql = """
                INSERT INTO fx_conversion
                  (trading_account_id, from_currency, to_currency, from_amount, to_amount, rate, fee_amount, sim_date)
                VALUES (?, ?, ?, ?, ?, ?, 0.0000, ?)
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, accountId);
            ps.setString(2, fromCcy);
            ps.setString(3, toCcy);
            ps.setBigDecimal(4, MoneyMath.scaleMoney(fromAmt));
            ps.setBigDecimal(5, MoneyMath.scaleMoney(toAmt));
            ps.setBigDecimal(6, effRate);
            ps.setObject(7, simDate);
            ps.executeUpdate();
        }
    }

    private record HoldingRow(long id, BigDecimal quantity, BigDecimal costBasisTotal) {
    }

    private static BigDecimal loadClosePrice(Connection conn, long pricePathId, long instrumentId, LocalDate simDate)
            throws SQLException {
        String sql = "SELECT close_price FROM price_path_bar WHERE price_path_id = ? AND instrument_id = ? AND bar_date = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, pricePathId);
            ps.setLong(2, instrumentId);
            ps.setObject(3, simDate);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getBigDecimal(1) : null;
            }
        }
    }

    private static long insertPendingOrder(Connection conn, long accountId, TradeRequest req, LocalDate simDate)
            throws SQLException {
        String sql = """
                INSERT INTO trade_order
                  (trading_account_id, instrument_id, side, order_type, quantity, status, client_request_id, placed_by, sim_date)
                VALUES (?, ?, ?, 'MARKET', ?, 'PENDING', ?, 'PLAYER', ?)
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, accountId);
            ps.setLong(2, req.instrumentId());
            ps.setString(3, req.side());
            ps.setBigDecimal(4, req.quantity());
            ps.setString(5, req.clientRequestId());
            ps.setObject(6, simDate);
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                rs.next();
                return rs.getLong(1);
            }
        }
    }

    private static void markOrderRejected(Connection conn, long orderId, String reason) throws SQLException {
        String sql = "UPDATE trade_order SET status = 'REJECTED', rejection_reason = ? WHERE id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, reason);
            ps.setLong(2, orderId);
            ps.executeUpdate();
        }
    }

    private static void markOrderFilled(Connection conn, long orderId, BigDecimal filledQty, BigDecimal avgPrice, BigDecimal feeTotal)
            throws SQLException {
        String sql = """
                UPDATE trade_order
                SET status = 'FILLED', filled_quantity = ?, avg_fill_price = ?, fee_total = ?, executed_at = NOW(3)
                WHERE id = ?
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setBigDecimal(1, filledQty);
            ps.setBigDecimal(2, avgPrice);
            ps.setBigDecimal(3, feeTotal);
            ps.setLong(4, orderId);
            ps.executeUpdate();
        }
    }

    private static HoldingRow lockHolding(Connection conn, long accountId, long instrumentId) throws SQLException {
        String sql = "SELECT id, quantity, cost_basis_total FROM holding WHERE trading_account_id = ? AND instrument_id = ? FOR UPDATE";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, accountId);
            ps.setLong(2, instrumentId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                return new HoldingRow(rs.getLong("id"), rs.getBigDecimal("quantity"), rs.getBigDecimal("cost_basis_total"));
            }
        }
    }

    private static void upsertBuyHolding(Connection conn, long accountId, long instrumentId, BigDecimal qty, BigDecimal capitalizedCost)
            throws SQLException {
        String sql = """
                INSERT INTO holding (trading_account_id, instrument_id, quantity, cost_basis_total)
                VALUES (?, ?, ?, ?)
                ON DUPLICATE KEY UPDATE
                  quantity = quantity + VALUES(quantity),
                  cost_basis_total = cost_basis_total + VALUES(cost_basis_total),
                  version = version + 1
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, accountId);
            ps.setLong(2, instrumentId);
            ps.setBigDecimal(3, qty);
            ps.setBigDecimal(4, capitalizedCost);
            ps.executeUpdate();
        }
    }

    private static void updateSellHolding(Connection conn, long holdingId, BigDecimal sellQty, BigDecimal costRemoved, BigDecimal realizedPnl)
            throws SQLException {
        String sql = """
                UPDATE holding
                SET quantity = quantity - ?,
                    cost_basis_total = cost_basis_total - ?,
                    realized_pnl = realized_pnl + ?,
                    version = version + 1
                WHERE id = ?
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setBigDecimal(1, sellQty);
            ps.setBigDecimal(2, costRemoved);
            ps.setBigDecimal(3, realizedPnl);
            ps.setLong(4, holdingId);
            ps.executeUpdate();
        }
    }

    private static void updateWalletBalance(Connection conn, long walletId, BigDecimal balanceAfter) throws SQLException {
        String sql = "UPDATE wallet SET available_balance = ?, version = version + 1 WHERE id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setBigDecimal(1, balanceAfter);
            ps.setLong(2, walletId);
            ps.executeUpdate();
        }
    }

    private static long insertTrade(
            Connection conn,
            long orderId,
            long accountId,
            TradeRequest req,
            BigDecimal fillPrice,
            BigDecimal gross,
            BigDecimal fee,
            BigDecimal netCashEffect,
            BigDecimal realizedPnl,
            String currencyCode,
            LocalDate simDate) throws SQLException {
        String sql = """
                INSERT INTO trade
                  (order_id, fill_seq, trading_account_id, instrument_id, side, quantity, price,
                   gross_amount, fee_amount, net_cash_effect, realized_pnl, currency_code, sim_date)
                VALUES (?, 1, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, orderId);
            ps.setLong(2, accountId);
            ps.setLong(3, req.instrumentId());
            ps.setString(4, req.side());
            ps.setBigDecimal(5, req.quantity());
            ps.setBigDecimal(6, fillPrice);
            ps.setBigDecimal(7, gross);
            ps.setBigDecimal(8, fee);
            ps.setBigDecimal(9, netCashEffect);
            if (realizedPnl == null) {
                ps.setNull(10, Types.DECIMAL);
            } else {
                ps.setBigDecimal(10, realizedPnl);
            }
            ps.setString(11, currencyCode);
            ps.setObject(12, simDate);
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                rs.next();
                return rs.getLong(1);
            }
        }
    }

    private static void insertSingleLedgerEntry(
            Connection conn,
            long walletId,
            String entryType,
            BigDecimal amount,
            BigDecimal balanceAfter,
            long tradeId,
            LocalDate simDate,
            String memo) throws SQLException {
        String sql = """
                INSERT INTO wallet_ledger (wallet_id, entry_type, amount, balance_after, trade_id, sim_date, memo)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, walletId);
            ps.setString(2, entryType);
            ps.setBigDecimal(3, amount);
            ps.setBigDecimal(4, balanceAfter);
            ps.setLong(5, tradeId);
            ps.setObject(6, simDate);
            ps.setString(7, memo);
            ps.executeUpdate();
        }
    }
}

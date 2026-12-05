package com.wsc.ai;

import com.wsc.common.tx.TransactionManager;
import com.wsc.fx.FxService;
import com.wsc.trading.TradeExecutionService;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Manages AI competitor accounts, evaluates modular strategies without future-data leakage,
 * executes AI orders through TradeExecutionService, and logs every decision to ai_decision_log.
 */
public class AiCompetitorService {

    public record AiCompetitorSummary(
            long tradingAccountId,
            int personaId,
            String code,
            String name,
            String strategyCode,
            String riskTolerance,
            String description,
            BigDecimal cashBalance,
            BigDecimal holdingsValue,
            BigDecimal netWorth,
            BigDecimal returnPct) {
    }

    public record AiDecisionView(
            long decisionId,
            String personaName,
            String strategyCode,
            String symbol,
            String decision,
            String rationale,
            LocalDate simDate) {
    }

    private static final BigDecimal AI_FEE_RATE = new BigDecimal("0.0005");
    private static final BigDecimal AI_FEE_MIN = new BigDecimal("1.00");

    private final TransactionManager txManager;
    private final TradeExecutionService tradeExecutionService;
    private final FxService fxService;

    public AiCompetitorService(
            TransactionManager txManager,
            TradeExecutionService tradeExecutionService,
            FxService fxService) {
        this.txManager = Objects.requireNonNull(txManager, "txManager");
        this.tradeExecutionService = Objects.requireNonNull(tradeExecutionService, "tradeExecutionService");
        this.fxService = Objects.requireNonNull(fxService, "fxService");
    }

    public void ensureAiAccountsForSimulation(Connection conn, long simulationId) throws SQLException {
        String personasSql = "SELECT id, starting_capital FROM ai_persona WHERE is_active = 1 ORDER BY id ASC";
        List<long[]> personas = new ArrayList<>();
        List<BigDecimal> capitals = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(personasSql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                personas.add(new long[]{rs.getLong("id")});
                capitals.add(rs.getBigDecimal("starting_capital"));
            }
        }

        for (int i = 0; i < personas.size(); i++) {
            long personaId = personas.get(i)[0];
            BigDecimal startCap = capitals.get(i);
            String findSql = "SELECT id FROM trading_account WHERE simulation_id = ? AND ai_persona_id = ?";
            Long accountId = null;
            try (PreparedStatement ps = conn.prepareStatement(findSql)) {
                ps.setLong(1, simulationId);
                ps.setLong(2, personaId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        accountId = rs.getLong("id");
                    }
                }
            }
            if (accountId == null) {
                String insAcct = """
                        INSERT INTO trading_account (account_type, user_id, ai_persona_id, simulation_id, base_currency, status)
                        VALUES ('AI', NULL, ?, ?, 'INR', 'ACTIVE')
                        """;
                try (PreparedStatement ps = conn.prepareStatement(insAcct, Statement.RETURN_GENERATED_KEYS)) {
                    ps.setLong(1, personaId);
                    ps.setLong(2, simulationId);
                    ps.executeUpdate();
                    try (ResultSet keys = ps.getGeneratedKeys()) {
                        keys.next();
                        accountId = keys.getLong(1);
                    }
                }
                String insWallet = """
                        INSERT IGNORE INTO wallet (trading_account_id, currency_code, available_balance, reserved_balance)
                        VALUES (?, 'INR', ?, 0.0000)
                        """;
                try (PreparedStatement ps = conn.prepareStatement(insWallet)) {
                    ps.setLong(1, accountId);
                    ps.setBigDecimal(2, startCap);
                    ps.executeUpdate();
                }
            }
        }
    }

    public void runDailyDecisions(Connection conn, long simulationId, long pricePathId, LocalDate simDate)
            throws SQLException {
        ensureAiAccountsForSimulation(conn, simulationId);

        // Select up to 6 active tradable instruments deterministically for AI evaluation
        String instSql = """
                SELECT i.id, i.symbol, i.currency_code
                FROM instrument i
                WHERE i.is_active = 1 AND i.is_tradable = 1
                ORDER BY i.id ASC
                LIMIT 8
                """;
        List<long[]> instIds = new ArrayList<>();
        List<String> instSymbols = new ArrayList<>();
        List<String> instCcys = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(instSql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                instIds.add(new long[]{rs.getLong("id")});
                instSymbols.add(rs.getString("symbol"));
                instCcys.add(rs.getString("currency_code"));
            }
        }
        if (instIds.isEmpty()) {
            return;
        }

        String aiAcctsSql = """
                SELECT ta.id AS account_id, ta.base_currency, ap.id AS persona_id, ap.strategy_code, ap.risk_tolerance,
                       w.available_balance
                FROM trading_account ta
                JOIN ai_persona ap ON ap.id = ta.ai_persona_id
                JOIN wallet w ON w.trading_account_id = ta.id AND w.currency_code = ta.base_currency
                WHERE ta.simulation_id = ? AND ta.account_type = 'AI' AND ta.status = 'ACTIVE'
                ORDER BY ap.id ASC
                """;
        List<Long> acctIds = new ArrayList<>();
        List<String> stratCodes = new ArrayList<>();
        List<String> riskLevels = new ArrayList<>();
        List<BigDecimal> cashes = new ArrayList<>();
        List<String> baseCcys = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(aiAcctsSql)) {
            ps.setLong(1, simulationId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    acctIds.add(rs.getLong("account_id"));
                    stratCodes.add(rs.getString("strategy_code"));
                    riskLevels.add(rs.getString("risk_tolerance"));
                    cashes.add(rs.getBigDecimal("available_balance"));
                    baseCcys.add(rs.getString("base_currency"));
                }
            }
        }

        for (int a = 0; a < acctIds.size(); a++) {
            long accountId = acctIds.get(a);
            AiStrategy strategy = AiStrategies.forCode(stratCodes.get(a));
            int maxPct = "LOW".equals(riskLevels.get(a)) ? 8 : ("MEDIUM".equals(riskLevels.get(a)) ? 12 : 18);
            BigDecimal availableCash = cashes.get(a);

            // Evaluate 1 instrument per persona per day (round-robin by date + persona) to keep execution fast & realistic
            int pick = Math.abs((int) ((simDate.toEpochDay() + a) % instIds.size()));
            long instId = instIds.get(pick)[0];
            String symbol = instSymbols.get(pick);
            String instCcy = instCcys.get(pick);
            String baseCcy = baseCcys.get(a);

            List<BigDecimal> closes = loadClosesUpToDate(conn, pricePathId, instId, simDate);
            if (closes.isEmpty()) {
                continue;
            }
            BigDecimal currentPrice = closes.get(closes.size() - 1);
            BigDecimal heldQty = loadHeldQty(conn, accountId, instId);
            BigDecimal fxRate = instCcy.equalsIgnoreCase(baseCcy)
                    ? BigDecimal.ONE
                    : fxService.getRateInConnection(conn, instCcy, baseCcy, simDate).rate();

            AiStrategy.StrategySignal signal = strategy.evaluate(new AiStrategy.StrategyContext(
                    instId, symbol, closes, currentPrice, heldQty, availableCash, fxRate, maxPct));

            Long orderId = null;
            if (("BUY".equals(signal.decision()) || "SELL".equals(signal.decision()))
                    && signal.quantity().signum() > 0) {
                String reqId = "ai-" + accountId + "-" + simDate + "-" + instId;
                TradeExecutionService.ExecutionResult res = tradeExecutionService.executeForAccountInConnection(
                        conn, accountId, baseCcy, pricePathId, simDate,
                        new TradeExecutionService.TradeRequest(
                                0L, "CAREER", instId, signal.decision(), signal.quantity(),
                                reqId, AI_FEE_RATE, AI_FEE_MIN, 0));
                orderId = res.orderId();
            }

            logDecision(conn, accountId, simDate, instId, signal.decision(), signal.rationale(), orderId);
        }
    }

    public List<AiCompetitorSummary> listCompetitorsForUser(long userId) throws SQLException {
        return txManager.inTransaction(conn -> {
            String simSql = """
                    SELECT id, price_path_id, sim_date
                    FROM simulation
                    WHERE user_id = ? AND kind = 'CAREER' AND status = 'ACTIVE'
                    """;
            long simId;
            long pathId;
            LocalDate simDate;
            try (PreparedStatement ps = conn.prepareStatement(simSql)) {
                ps.setLong(1, userId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        return List.of();
                    }
                    simId = rs.getLong("id");
                    pathId = rs.getLong("price_path_id");
                    simDate = rs.getObject("sim_date", LocalDate.class);
                }
            }
            ensureAiAccountsForSimulation(conn, simId);

            String sql = """
                    SELECT ta.id AS account_id, ap.id AS persona_id, ap.code, ap.name, ap.strategy_code,
                           ap.risk_tolerance, ap.description, ap.starting_capital, w.available_balance,
                           COALESCE(SUM(
                               CASE WHEN h.quantity > 0 AND b.close_price IS NOT NULL THEN
                                   h.quantity * b.close_price * COALESCE(
                                       CASE WHEN i.currency_code = ta.base_currency THEN 1.0
                                            ELSE (SELECT r.rate FROM fx_rate r
                                                  WHERE r.base_currency = i.currency_code AND r.quote_currency = ta.base_currency
                                                    AND r.rate_date <= ? ORDER BY r.rate_date DESC LIMIT 1)
                                       END, 1.0)
                               ELSE 0 END
                           ), 0.0000) AS holdings_val
                    FROM trading_account ta
                    JOIN ai_persona ap ON ap.id = ta.ai_persona_id
                    JOIN wallet w ON w.trading_account_id = ta.id AND w.currency_code = ta.base_currency
                    LEFT JOIN holding h ON h.trading_account_id = ta.id AND h.quantity > 0
                    LEFT JOIN instrument i ON i.id = h.instrument_id
                    LEFT JOIN price_path_bar b ON b.price_path_id = ? AND b.instrument_id = h.instrument_id AND b.bar_date = ?
                    WHERE ta.simulation_id = ? AND ta.account_type = 'AI'
                    GROUP BY ta.id, ap.id, ap.code, ap.name, ap.strategy_code, ap.risk_tolerance, ap.description, ap.starting_capital, w.available_balance
                    ORDER BY (w.available_balance + holdings_val) DESC
                    """;
            List<AiCompetitorSummary> list = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setObject(1, simDate);
                ps.setLong(2, pathId);
                ps.setObject(3, simDate);
                ps.setLong(4, simId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        BigDecimal startCap = rs.getBigDecimal("starting_capital");
                        BigDecimal cash = rs.getBigDecimal("available_balance").setScale(2, RoundingMode.HALF_UP);
                        BigDecimal holdVal = rs.getBigDecimal("holdings_val").setScale(2, RoundingMode.HALF_UP);
                        BigDecimal netWorth = cash.add(holdVal).setScale(2, RoundingMode.HALF_UP);
                        BigDecimal retPct = startCap.signum() > 0
                                ? netWorth.subtract(startCap).multiply(BigDecimal.valueOf(100))
                                        .divide(startCap, 2, RoundingMode.HALF_UP)
                                : BigDecimal.ZERO;
                        list.add(new AiCompetitorSummary(
                                rs.getLong("account_id"),
                                rs.getInt("persona_id"),
                                rs.getString("code"),
                                rs.getString("name"),
                                rs.getString("strategy_code"),
                                rs.getString("risk_tolerance"),
                                rs.getString("description"),
                                cash,
                                holdVal,
                                netWorth,
                                retPct));
                    }
                }
            }
            return list;
        });
    }

    public List<AiDecisionView> listRecentDecisionsForUser(long userId, int limit) throws SQLException {
        return txManager.inTransaction(conn -> {
            String sql = """
                    SELECT l.id, ap.name AS persona_name, ap.strategy_code, COALESCE(i.symbol, '-') AS symbol,
                           l.decision, l.rationale, l.sim_date
                    FROM ai_decision_log l
                    JOIN trading_account ta ON ta.id = l.trading_account_id
                    JOIN simulation s ON s.id = ta.simulation_id
                    JOIN ai_persona ap ON ap.id = ta.ai_persona_id
                    LEFT JOIN instrument i ON i.id = l.instrument_id
                    WHERE s.user_id = ? AND s.kind = 'CAREER' AND s.status = 'ACTIVE'
                    ORDER BY l.id DESC
                    LIMIT ?
                    """;
            List<AiDecisionView> list = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setLong(1, userId);
                ps.setInt(2, limit);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        list.add(new AiDecisionView(
                                rs.getLong("id"),
                                rs.getString("persona_name"),
                                rs.getString("strategy_code"),
                                rs.getString("symbol"),
                                rs.getString("decision"),
                                rs.getString("rationale"),
                                rs.getObject("sim_date", LocalDate.class)));
                    }
                }
            }
            return list;
        });
    }

    private static List<BigDecimal> loadClosesUpToDate(Connection conn, long pathId, long instId, LocalDate simDate)
            throws SQLException {
        String sql = """
                SELECT close_price
                FROM price_path_bar
                WHERE price_path_id = ? AND instrument_id = ? AND bar_date <= ?
                ORDER BY bar_date ASC
                """;
        List<BigDecimal> closes = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, pathId);
            ps.setLong(2, instId);
            ps.setObject(3, simDate);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    closes.add(rs.getBigDecimal("close_price"));
                }
            }
        }
        return closes;
    }

    private static BigDecimal loadHeldQty(Connection conn, long accountId, long instId) throws SQLException {
        String sql = "SELECT quantity FROM holding WHERE trading_account_id = ? AND instrument_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, accountId);
            ps.setLong(2, instId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getBigDecimal("quantity") : BigDecimal.ZERO;
            }
        }
    }

    private static void logDecision(
            Connection conn,
            long accountId,
            LocalDate simDate,
            long instId,
            String decision,
            String rationale,
            Long orderId) throws SQLException {
        String sql = """
                INSERT INTO ai_decision_log (trading_account_id, sim_date, instrument_id, decision, rationale, order_id)
                VALUES (?, ?, ?, ?, ?, ?)
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, accountId);
            ps.setObject(2, simDate);
            ps.setLong(3, instId);
            ps.setString(4, decision);
            ps.setString(5, rationale.length() > 250 ? rationale.substring(0, 250) : rationale);
            if (orderId != null) {
                ps.setLong(6, orderId);
            } else {
                ps.setNull(6, Types.BIGINT);
            }
            ps.executeUpdate();
        }
    }
}

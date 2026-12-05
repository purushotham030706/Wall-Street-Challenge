package com.wsc.career;

import com.wsc.common.tx.TransactionManager;
import com.wsc.market.DemoMarketService;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;

/**
 * Application service for creating and loading user trading careers with INR 10,00,000 starting capital.
 */
public class CareerService {

    public static final BigDecimal DEFAULT_STARTING_CAPITAL = new BigDecimal("1000000.0000");

    public record CareerSummary(
            long careerId,
            long simulationId,
            long tradingAccountId,
            String status,
            LocalDate simDate,
            BigDecimal startingBalance,
            BigDecimal availableCash,
            int totalTrades,
            long xp,
            int levelNo) {
    }

    private final TransactionManager txManager;
    private final CareerOwnershipService ownershipService;
    private final DemoMarketService demoMarketService;

    public CareerService(
            TransactionManager txManager,
            CareerOwnershipService ownershipService,
            DemoMarketService demoMarketService) {
        this.txManager = Objects.requireNonNull(txManager, "txManager");
        this.ownershipService = Objects.requireNonNull(ownershipService, "ownershipService");
        this.demoMarketService = Objects.requireNonNull(demoMarketService, "demoMarketService");
    }

    public Optional<CareerSummary> findCareerForUser(long userId) throws SQLException {
        return txManager.inTransaction(conn -> queryCareer(conn, userId));
    }

    public CareerSummary createCareerForUser(long userId) throws SQLException {
        return txManager.inTransaction(conn -> {
            DemoMarketService.WorldPathInfo world = demoMarketService.ensureWorldPathAndBars(conn);
            ownershipService.createCareerForUser(
                    conn,
                    userId,
                    world.pricePathId(),
                    world.baseDate(),
                    DEFAULT_STARTING_CAPITAL);
            return queryCareer(conn, userId)
                    .orElseThrow(() -> new IllegalStateException("Career creation failed for user " + userId));
        });
    }

    private static Optional<CareerSummary> queryCareer(Connection conn, long userId) throws SQLException {
        String sql = """
                SELECT c.id AS career_id, c.simulation_id, c.trading_account_id, c.status,
                       s.sim_date, c.starting_balance, w.available_balance,
                       c.total_trades, c.xp, c.level_no
                FROM career c
                JOIN simulation s ON s.id = c.simulation_id
                JOIN wallet w ON w.trading_account_id = c.trading_account_id AND w.currency_code = 'INR'
                WHERE c.user_id = ?
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return Optional.empty();
                }
                return Optional.of(new CareerSummary(
                        rs.getLong("career_id"),
                        rs.getLong("simulation_id"),
                        rs.getLong("trading_account_id"),
                        rs.getString("status"),
                        rs.getObject("sim_date", LocalDate.class),
                        rs.getBigDecimal("starting_balance"),
                        rs.getBigDecimal("available_balance"),
                        rs.getInt("total_trades"),
                        rs.getLong("xp"),
                        rs.getInt("level_no")));
            }
        }
    }
}

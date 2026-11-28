package com.wsc.career;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.Objects;

/**
 * Transactional ownership enforcement for career, simulation, and trading_account.
 * Works alongside database composite FKs (fk_account_sim_user, fk_career_sim_user,
 * fk_career_account_owner) and additionally verifies simulation.kind = 'CAREER',
 * which MySQL cannot link via FK due to ENUM vs VARCHAR column types.
 */
public final class CareerOwnershipService {

    public record CareerLink(long careerId, long userId, long simulationId, long tradingAccountId) {
    }

    public CareerLink verifyCareerOwnership(Connection conn, long expectedUserId, long careerId) throws SQLException {
        Objects.requireNonNull(conn, "conn");
        String sql = """
                SELECT c.id, c.user_id, c.simulation_id, c.trading_account_id,
                       s.user_id AS sim_user_id, s.kind AS sim_kind,
                       ta.user_id AS acct_user_id, ta.simulation_id AS acct_sim_id, ta.account_type
                FROM career c
                JOIN simulation s ON s.id = c.simulation_id
                JOIN trading_account ta ON ta.id = c.trading_account_id
                WHERE c.id = ?
                FOR UPDATE
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, careerId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new IllegalArgumentException("Career not found: " + careerId);
                }
                long careerUserId = rs.getLong("user_id");
                long simId = rs.getLong("simulation_id");
                long acctId = rs.getLong("trading_account_id");
                long simUserId = rs.getLong("sim_user_id");
                String simKind = rs.getString("sim_kind");
                long acctUserId = rs.getLong("acct_user_id");
                long acctSimId = rs.getLong("acct_sim_id");
                String acctType = rs.getString("account_type");

                if (careerUserId != expectedUserId || simUserId != expectedUserId || acctUserId != expectedUserId) {
                    throw new SecurityException("Ownership mismatch across career/simulation/trading_account");
                }
                if (acctSimId != simId) {
                    throw new IllegalStateException("Trading account simulation mismatch");
                }
                if (!"CAREER".equals(simKind) || !"CAREER".equals(acctType)) {
                    throw new IllegalStateException("Career must link strictly to CAREER simulation and CAREER account");
                }
                return new CareerLink(careerId, careerUserId, simId, acctId);
            }
        }
    }

    public CareerLink createCareerForUser(Connection conn, long userId, long worldPathId, LocalDate baseDate, BigDecimal startingCapital)
            throws SQLException {
        Objects.requireNonNull(conn, "conn");
        Objects.requireNonNull(baseDate, "baseDate");
        Objects.requireNonNull(startingCapital, "startingCapital");
        if (startingCapital.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("startingCapital must be > 0");
        }

        // Idempotency check under user-level lock
        String existingSql = "SELECT id, user_id, simulation_id, trading_account_id FROM career WHERE user_id = ? FOR UPDATE";
        try (PreparedStatement ps = conn.prepareStatement(existingSql)) {
            ps.setLong(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return new CareerLink(rs.getLong(1), rs.getLong(2), rs.getLong(3), rs.getLong(4));
                }
            }
        }

        long simId = insertCareerSimulation(conn, userId, worldPathId, baseDate);
        long accountId = insertCareerAccount(conn, userId, simId);
        long walletId = insertInrWallet(conn, accountId, startingCapital);
        insertInitialFundingLedger(conn, walletId, startingCapital, baseDate);
        long careerId = insertCareerRow(conn, userId, simId, accountId, startingCapital);

        return verifyCareerOwnership(conn, userId, careerId);
    }

    private static long insertCareerSimulation(Connection conn, long userId, long worldPathId, LocalDate simDate)
            throws SQLException {
        String sql = """
                INSERT INTO simulation (kind, user_id, price_path_id, sim_date, status)
                VALUES ('CAREER', ?, ?, ?, 'ACTIVE')
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, userId);
            ps.setLong(2, worldPathId);
            ps.setObject(3, simDate);
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                rs.next();
                return rs.getLong(1);
            }
        }
    }

    private static long insertCareerAccount(Connection conn, long userId, long simId) throws SQLException {
        String sql = """
                INSERT INTO trading_account (account_type, user_id, ai_persona_id, simulation_id, base_currency, status)
                VALUES ('CAREER', ?, NULL, ?, 'INR', 'ACTIVE')
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, userId);
            ps.setLong(2, simId);
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                rs.next();
                return rs.getLong(1);
            }
        }
    }

    private static long insertInrWallet(Connection conn, long accountId, BigDecimal initialBalance) throws SQLException {
        String sql = """
                INSERT INTO wallet (trading_account_id, currency_code, available_balance, reserved_balance)
                VALUES (?, 'INR', ?, 0.0000)
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, accountId);
            ps.setBigDecimal(2, initialBalance);
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                rs.next();
                return rs.getLong(1);
            }
        }
    }

    private static void insertInitialFundingLedger(Connection conn, long walletId, BigDecimal amount, LocalDate simDate)
            throws SQLException {
        String sql = """
                INSERT INTO wallet_ledger (wallet_id, entry_type, amount, balance_after, sim_date, memo)
                VALUES (?, 'INITIAL_FUNDING', ?, ?, ?, 'Initial career funding')
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, walletId);
            ps.setBigDecimal(2, amount);
            ps.setBigDecimal(3, amount);
            ps.setObject(4, simDate);
            ps.executeUpdate();
        }
    }

    private static long insertCareerRow(Connection conn, long userId, long simId, long accountId, BigDecimal startingBalance)
            throws SQLException {
        String sql = """
                INSERT INTO career (user_id, simulation_id, trading_account_id, account_type, status, starting_balance)
                VALUES (?, ?, ?, 'CAREER', 'ACTIVE', ?)
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, userId);
            ps.setLong(2, simId);
            ps.setLong(3, accountId);
            ps.setBigDecimal(4, startingBalance);
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                rs.next();
                return rs.getLong(1);
            }
        }
    }
}

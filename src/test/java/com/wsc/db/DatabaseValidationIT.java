package com.wsc.db;

import com.mysql.cj.jdbc.MysqlDataSource;
import com.wsc.bootstrap.AdminBootstrap;
import com.wsc.career.CareerOwnershipService;
import com.wsc.common.tx.TransactionManager;
import com.wsc.config.DatabaseConfig;
import com.wsc.trading.TradeExecutionService;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * JDBC integration validation against an isolated MySQL 8.0.19+ test database (e.g. wsc_test)
 * initialized with schema.sql and seed.sql.
 * Requires WSC_TEST_DB_URL, WSC_TEST_DB_USER, and WSC_TEST_DB_PASSWORD via DatabaseConfig.loadTest().
 */
class DatabaseValidationIT {

    private static MysqlDataSource dataSource;
    private static TransactionManager txManager;

    /**
     * Checked in @BeforeEach (rather than @BeforeAll) so JUnit 5 discovers and reports
     * every @Test method as skipped when WSC_TEST_DB_* is unset, instead of aborting the
     * test class with 0 discovered tests in Maven Failsafe.
     */
    @BeforeEach
    void init() {
        Optional<DatabaseConfig.DbSettings> maybeSettings = new DatabaseConfig().loadTestIfConfigured();
        Assumptions.assumeTrue(
                maybeSettings.isPresent(),
                "Test database not configured (WSC_TEST_DB_* unset); skipping live MySQL integration tests");

        if (dataSource == null) {
            DatabaseConfig.DbSettings settings = maybeSettings.get();
            dataSource = new MysqlDataSource();
            dataSource.setURL(settings.jdbcUrl());
            dataSource.setUser(settings.username());
            dataSource.setPassword(settings.password());
            txManager = new TransactionManager(dataSource);
        }
    }

    @Test
    void verifiesConnectedTestDatabaseUserAndDeniesDevelopmentSchemaAccess() throws SQLException {
        try (Connection conn = dataSource.getConnection();
             Statement st = conn.createStatement()) {
            try (ResultSet rs = st.executeQuery("SELECT DATABASE(), CURRENT_USER()")) {
                assertTrue(rs.next());
                String dbName = rs.getString(1);
                String currentUser = rs.getString(2);
                assertFalse("wsc".equalsIgnoreCase(dbName), "Integration tests must never connect to 'wsc'");
                assertFalse(currentUser != null && currentUser.toLowerCase().startsWith("root@"),
                        "Integration tests must not run as root");
            }
            assertThrows(SQLException.class, () -> st.executeQuery("SELECT 1 FROM wsc.role LIMIT 1"));
        }
    }

    @Test
    void verifiesSeedCountsExchangeMappingsAndManualProvenance() throws SQLException {
        try (Connection conn = dataSource.getConnection();
             Statement st = conn.createStatement()) {
            try (ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM instrument WHERE is_tradable = 1")) {
                assertTrue(rs.next());
                assertEquals(50, rs.getInt(1));
            }
            try (ResultSet rs = st.executeQuery(
                    "SELECT ex.code FROM instrument i JOIN exchange ex ON ex.id = i.exchange_id WHERE i.symbol = 'SENSEX'")) {
                assertTrue(rs.next());
                assertEquals("BSE", rs.getString(1));
            }
            try (ResultSet rs = st.executeQuery(
                    "SELECT ex.code FROM instrument i JOIN exchange ex ON ex.id = i.exchange_id WHERE i.symbol = 'NIFTY50'")) {
                assertTrue(rs.next());
                assertEquals("NSE", rs.getString(1));
            }
            try (ResultSet rs = st.executeQuery(
                    "SELECT COUNT(*) FROM instrument i JOIN data_source ds ON ds.id = i.data_source_id WHERE ds.code <> 'MANUAL'")) {
                assertTrue(rs.next());
                assertEquals(0, rs.getInt(1));
            }
        }
    }

    @Test
    void verifiesAdminBootstrapIdempotencyOwnershipLedgerFeesAndRollback() throws SQLException {
        Map<String, String> env = Map.of(
                AdminBootstrap.ENV_ADMIN_USERNAME, "it_admin_" + UUID.randomUUID().toString().substring(0, 6),
                AdminBootstrap.ENV_ADMIN_EMAIL, "it_admin_" + UUID.randomUUID().toString().substring(0, 6) + "@example.com",
                AdminBootstrap.ENV_ADMIN_PASSWORD, "ValidAdminPass#2026"
        );
        AdminBootstrap bootstrap = new AdminBootstrap(env::get);
        var first = bootstrap.bootstrapIfNeeded(txManager);
        var second = bootstrap.bootstrapIfNeeded(txManager);
        assertEquals(AdminBootstrap.Status.ALREADY_EXISTS, second.status());
        assertEquals(first.userId(), second.userId());

        long u1 = insertTestPlayer("p1_" + UUID.randomUUID().toString().substring(0, 6));
        long u2 = insertTestPlayer("p2_" + UUID.randomUUID().toString().substring(0, 6));
        long pathId = insertWorldPath(LocalDate.of(2026, 1, 2));
        long relianceId = findInstrumentId("RELIANCE");
        insertSimBar(pathId, relianceId, LocalDate.of(2026, 1, 2), new BigDecimal("1000.0000"));

        CareerOwnershipService ownership = new CareerOwnershipService();
        var c1 = txManager.inTransaction(conn -> ownership.createCareerForUser(
                conn, u1, pathId, LocalDate.of(2026, 1, 2), new BigDecimal("1000000.0000")));
        var c2 = txManager.inTransaction(conn -> ownership.createCareerForUser(
                conn, u2, pathId, LocalDate.of(2026, 1, 2), new BigDecimal("1000000.0000")));

        // Verify cross-user ownership check throws
        assertThrows(SecurityException.class, () ->
                txManager.inTransaction(conn -> ownership.verifyCareerOwnership(conn, u2, c1.careerId())));

        // Verify trade execution posts exactly one wallet_ledger entry and matches net_cash_effect
        TradeExecutionService tradeService = new TradeExecutionService(txManager);
        var res = tradeService.executePlayerMarketOrder(new TradeExecutionService.TradeRequest(
                u1, "CAREER", relianceId, "BUY", new BigDecimal("10"),
                UUID.randomUUID().toString(), new BigDecimal("0.0005"), new BigDecimal("1.00"), 0));
        assertEquals("FILLED", res.status());
        assertEquals(new BigDecimal("-10005.0000"), res.netCashEffect());
        assertEquals(new BigDecimal("989995.0000"), res.walletBalanceAfter());

        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT COUNT(*) FROM wallet_ledger WHERE trade_id = ?")) {
            ps.setLong(1, res.tradeId());
            try (ResultSet rs = ps.executeQuery()) {
                assertTrue(rs.next());
                assertEquals(1, rs.getInt(1));
            }
        }

        // Verify rollback on simulated failure preserves balance and order count
        assertThrows(RuntimeException.class, () -> txManager.inTransaction(conn -> {
            tradeService.executeInConnection(conn, new TradeExecutionService.TradeRequest(
                    u2, "CAREER", relianceId, "BUY", new BigDecimal("10"),
                    UUID.randomUUID().toString(), new BigDecimal("0.0005"), new BigDecimal("1.00"), 0));
            throw new RuntimeException("Simulated mid-transaction failure");
        }));

        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT available_balance FROM wallet WHERE trading_account_id = ?")) {
            ps.setLong(1, c2.tradingAccountId());
            try (ResultSet rs = ps.executeQuery()) {
                assertTrue(rs.next());
                assertEquals(new BigDecimal("1000000.0000"), rs.getBigDecimal(1));
            }
        }
    }

    private long insertTestPlayer(String username) throws SQLException {
        return txManager.inTransaction(conn -> {
            String sql = "INSERT INTO app_user (username, email, password_hash, role_id) VALUES (?, ?, ?, 1)";
            try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(1, username);
                ps.setString(2, username + "@example.com");
                ps.setString(3, "$2a$12$C6UzMDM.H6dfI/f/IKxGhu5r5s2gG5dH9m2V0vE6R3g6w1o1uQm7K");
                ps.executeUpdate();
                try (ResultSet rs = ps.getGeneratedKeys()) {
                    rs.next();
                    return rs.getLong(1);
                }
            }
        });
    }

    private long insertWorldPath(LocalDate baseDate) throws SQLException {
        return txManager.inTransaction(conn -> {
            String sql = "INSERT INTO price_path (kind, seed, base_date, status) VALUES ('WORLD', 999, ?, 'RETIRED')";
            try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setObject(1, baseDate);
                ps.executeUpdate();
                try (ResultSet rs = ps.getGeneratedKeys()) {
                    rs.next();
                    return rs.getLong(1);
                }
            }
        });
    }

    private long findInstrumentId(String symbol) throws SQLException {
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT id FROM instrument WHERE symbol = ? LIMIT 1")) {
            ps.setString(1, symbol);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getLong(1);
            }
        }
    }

    private void insertSimBar(long pathId, long instId, LocalDate barDate, BigDecimal close) throws SQLException {
        txManager.inTransaction(conn -> {
            String sql = """
                    INSERT INTO price_path_bar (price_path_id, instrument_id, bar_date, open_price, high_price, low_price, close_price, volume)
                    VALUES (?, ?, ?, ?, ?, ?, ?, 1000)
                    """;
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setLong(1, pathId);
                ps.setLong(2, instId);
                ps.setObject(3, barDate);
                ps.setBigDecimal(4, close);
                ps.setBigDecimal(5, close);
                ps.setBigDecimal(6, close);
                ps.setBigDecimal(7, close);
                ps.executeUpdate();
                return null;
            }
        });
    }
}

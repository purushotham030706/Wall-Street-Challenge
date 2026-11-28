package com.wsc.bootstrap;

import com.wsc.common.tx.TransactionManager;
import com.wsc.security.PasswordHasher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Objects;
import java.util.function.UnaryOperator;
import java.util.regex.Pattern;

/**
 * One-time idempotent administrator bootstrap.
 * Reads credentials from environment variables, hashes with BCrypt,
 * and never logs or commits plaintext credentials.
 */
public final class AdminBootstrap {

    private static final Logger LOG = LoggerFactory.getLogger(AdminBootstrap.class);

    public static final String ENV_DB_URL = "WSC_DB_URL";
    public static final String ENV_DB_USER = "WSC_DB_USER";
    public static final String ENV_DB_PASSWORD = "WSC_DB_PASSWORD";
    public static final String ENV_ADMIN_USERNAME = "WSC_ADMIN_USERNAME";
    public static final String ENV_ADMIN_EMAIL = "WSC_ADMIN_EMAIL";
    public static final String ENV_ADMIN_PASSWORD = "WSC_ADMIN_PASSWORD";

    private static final String DEFAULT_ADMIN_USERNAME = "admin";
    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[A-Za-z0-9_.-]{3,30}$");
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    public enum Status {
        CREATED,
        ALREADY_EXISTS
    }

    public record Result(Status status, Long userId) {
    }

    public record Credentials(String username, String email, String passwordHash) {
        @Override
        public String toString() {
            return "Credentials[username=" + username + ", email=" + email + ", passwordHash=<REDACTED>]";
        }
    }

    private final UnaryOperator<String> envLookup;

    public AdminBootstrap() {
        this(System::getenv);
    }

    public AdminBootstrap(UnaryOperator<String> envLookup) {
        this.envLookup = Objects.requireNonNull(envLookup, "envLookup");
    }

    public Credentials loadCredentialsFromEnv() {
        String rawUsername = envLookup.apply(ENV_ADMIN_USERNAME);
        String username = (rawUsername == null || rawUsername.isBlank())
                ? DEFAULT_ADMIN_USERNAME
                : rawUsername.trim();
        String email = requireNonBlankEnv(ENV_ADMIN_EMAIL);
        String rawPassword = requireNonBlankEnv(ENV_ADMIN_PASSWORD);

        if (!USERNAME_PATTERN.matcher(username).matches()) {
            throw new IllegalArgumentException(
                    "Invalid " + ENV_ADMIN_USERNAME + ": must be 3-30 chars of [A-Za-z0-9_.-]");
        }
        if (!EMAIL_PATTERN.matcher(email).matches() || email.length() > 254) {
            throw new IllegalArgumentException("Invalid " + ENV_ADMIN_EMAIL);
        }

        // Hash immediately so rawPassword is never retained in the returned object.
        String passwordHash = PasswordHasher.hash(rawPassword);
        return new Credentials(username, email, passwordHash);
    }

    public Result bootstrapIfNeeded(TransactionManager txManager) throws SQLException {
        Objects.requireNonNull(txManager, "txManager");
        Credentials creds = loadCredentialsFromEnv();

        return txManager.inTransaction(conn -> bootstrapInConnection(conn, creds));
    }

    public Result bootstrapInConnection(Connection conn, Credentials creds) throws SQLException {
        Objects.requireNonNull(conn, "conn");
        Objects.requireNonNull(creds, "creds");

        // Lock existing ADMIN rows (if any) so concurrent startup/bootstrap runs cannot create duplicates.
        String checkSql = """
                SELECT u.id
                FROM app_user u
                JOIN role r ON r.id = u.role_id
                WHERE r.code = 'ADMIN'
                ORDER BY u.id
                LIMIT 1
                FOR UPDATE
                """;
        try (PreparedStatement ps = conn.prepareStatement(checkSql);
             ResultSet rs = ps.executeQuery()) {
            if (rs.next()) {
                long existingId = rs.getLong(1);
                LOG.info("AdminBootstrap skipped: ADMIN account already exists (user_id={}).", existingId);
                return new Result(Status.ALREADY_EXISTS, existingId);
            }
        }

        int adminRoleId = resolveAdminRoleId(conn);

        long userId;
        String insertUserSql = """
                INSERT INTO app_user (username, email, password_hash, role_id, status)
                VALUES (?, ?, ?, ?, 'ACTIVE')
                """;
        try (PreparedStatement ps = conn.prepareStatement(insertUserSql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, creds.username());
            ps.setString(2, creds.email());
            ps.setString(3, creds.passwordHash());
            ps.setInt(4, adminRoleId);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("Failed to retrieve generated app_user.id");
                }
                userId = keys.getLong(1);
            }
        }

        String insertProfileSql = """
                INSERT INTO investor_profile (user_id, display_name, risk_tolerance, base_currency, visibility)
                VALUES (?, ?, 'MEDIUM', 'INR', 'PRIVATE')
                """;
        try (PreparedStatement ps = conn.prepareStatement(insertProfileSql)) {
            ps.setLong(1, userId);
            ps.setString(2, creds.username());
            ps.executeUpdate();
        }

        String insertPrefSql = """
                INSERT INTO user_preference (user_id, theme, locale, timezone)
                VALUES (?, 'DARK', 'en-IN', 'Asia/Kolkata')
                """;
        try (PreparedStatement ps = conn.prepareStatement(insertPrefSql)) {
            ps.setLong(1, userId);
            ps.executeUpdate();
        }

        String insertAuditSql = """
                INSERT INTO audit_log (user_id, action, entity_type, entity_id, details)
                VALUES (?, 'ADMIN_BOOTSTRAP', 'app_user', ?, JSON_OBJECT('username', ?))
                """;
        try (PreparedStatement ps = conn.prepareStatement(insertAuditSql)) {
            ps.setLong(1, userId);
            ps.setString(2, Long.toString(userId));
            ps.setString(3, creds.username());
            ps.executeUpdate();
        }

        LOG.info("AdminBootstrap created initial ADMIN account (user_id={}, username={}).", userId, creds.username());
        return new Result(Status.CREATED, userId);
    }

    private static int resolveAdminRoleId(Connection conn) throws SQLException {
        String sql = "SELECT id FROM role WHERE code = 'ADMIN'";
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            if (!rs.next()) {
                throw new IllegalStateException("role 'ADMIN' is missing; run seed.sql before AdminBootstrap");
            }
            return rs.getInt(1);
        }
    }

    private String requireNonBlankEnv(String name) {
        String val = envLookup.apply(name);
        if (val == null || val.isBlank()) {
            throw new IllegalStateException("Missing required environment variable: " + name);
        }
        return val.trim();
    }

    public static void main(String[] args) throws Exception {
        AdminBootstrap bootstrap = new AdminBootstrap();
        String dbUrl = bootstrap.requireNonBlankEnv(ENV_DB_URL);
        String dbUser = bootstrap.requireNonBlankEnv(ENV_DB_USER);
        String dbPassword = bootstrap.requireNonBlankEnv(ENV_DB_PASSWORD);
        Credentials creds = bootstrap.loadCredentialsFromEnv();

        try (Connection conn = DriverManager.getConnection(dbUrl, dbUser, dbPassword)) {
            conn.setAutoCommit(false);
            try {
                Result result = bootstrap.bootstrapInConnection(conn, creds);
                conn.commit();
                System.out.println("AdminBootstrap result: " + result.status() + " (user_id=" + result.userId() + ")");
            } catch (Exception ex) {
                conn.rollback();
                throw ex;
            }
        }
    }
}

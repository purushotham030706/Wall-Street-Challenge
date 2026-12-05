package com.wsc.auth;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.Instant;
import java.util.Optional;

/**
 * JDBC DAO for user registration, credential lookup, login attempt tracking, and auth audit logging.
 */
public class UserAuthDao {

    public static final String PLAYER_ROLE_CODE = "PLAYER";

    public boolean existsByUsername(Connection conn, String username) throws SQLException {
        String sql = "SELECT 1 FROM app_user WHERE username = ? LIMIT 1";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public boolean existsByEmail(Connection conn, String email) throws SQLException {
        String sql = "SELECT 1 FROM app_user WHERE email = ? LIMIT 1";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, email);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public Optional<UserAccount> findByUsernameOrEmail(Connection conn, String normalizedIdentifier)
            throws SQLException {
        String sql = """
                SELECT u.id, u.username, u.email, u.password_hash, r.code AS role_code, u.status, u.last_login_at
                FROM app_user u
                JOIN role r ON r.id = u.role_id
                WHERE u.username = ? OR u.email = ?
                LIMIT 1
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, normalizedIdentifier);
            ps.setString(2, normalizedIdentifier);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return Optional.empty();
                }
                Timestamp lastLoginTs = rs.getTimestamp("last_login_at");
                Instant lastLoginAt = lastLoginTs != null ? lastLoginTs.toInstant() : null;
                return Optional.of(new UserAccount(
                        rs.getLong("id"),
                        rs.getString("username"),
                        rs.getString("email"),
                        rs.getString("password_hash"),
                        rs.getString("role_code"),
                        rs.getString("status"),
                        lastLoginAt));
            }
        }
    }

    public int resolveRoleId(Connection conn, String roleCode) throws SQLException {
        String sql = "SELECT id FROM role WHERE code = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, roleCode);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new IllegalStateException("Required role missing in role table: " + roleCode);
                }
                return rs.getInt(1);
            }
        }
    }

    public long insertUser(Connection conn, String username, String email, String passwordHash, int roleId)
            throws SQLException {
        String sql = """
                INSERT INTO app_user (username, email, password_hash, role_id, status)
                VALUES (?, ?, ?, ?, 'ACTIVE')
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, username);
            ps.setString(2, email);
            ps.setString(3, passwordHash);
            ps.setInt(4, roleId);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("Failed to retrieve generated app_user.id");
                }
                return keys.getLong(1);
            }
        }
    }

    public void insertInvestorProfile(Connection conn, long userId, String displayName) throws SQLException {
        String sql = """
                INSERT INTO investor_profile (user_id, display_name, risk_tolerance, base_currency, visibility)
                VALUES (?, ?, 'MEDIUM', 'INR', 'PUBLIC')
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, userId);
            ps.setString(2, displayName);
            ps.executeUpdate();
        }
    }

    public void insertUserPreference(Connection conn, long userId) throws SQLException {
        String sql = """
                INSERT INTO user_preference (user_id, theme, locale, timezone)
                VALUES (?, 'DARK', 'en-IN', 'Asia/Kolkata')
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, userId);
            ps.executeUpdate();
        }
    }

    public void updateLastLogin(Connection conn, long userId) throws SQLException {
        String sql = "UPDATE app_user SET last_login_at = UTC_TIMESTAMP(3) WHERE id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, userId);
            ps.executeUpdate();
        }
    }

    public void insertLoginAttempt(Connection conn, String identifier, String ipAddress, boolean success)
            throws SQLException {
        String sql = "INSERT INTO login_attempt (identifier, ip_address, success) VALUES (?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, identifier);
            ps.setString(2, ipAddress);
            ps.setBoolean(3, success);
            ps.executeUpdate();
        }
    }

    public void insertAuditLog(
            Connection conn,
            Long userId,
            String action,
            String entityType,
            String entityId,
            String usernameDetail,
            String ipAddress) throws SQLException {
        String sql = """
                INSERT INTO audit_log (user_id, action, entity_type, entity_id, details, ip_address)
                VALUES (?, ?, ?, ?, JSON_OBJECT('username', ?), ?)
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            if (userId != null) {
                ps.setLong(1, userId);
            } else {
                ps.setNull(1, Types.BIGINT);
            }
            ps.setString(2, action);
            ps.setString(3, entityType);
            ps.setString(4, entityId);
            ps.setString(5, usernameDetail);
            ps.setString(6, ipAddress);
            ps.executeUpdate();
        }
    }
}

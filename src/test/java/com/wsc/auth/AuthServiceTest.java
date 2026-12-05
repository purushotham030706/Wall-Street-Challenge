package com.wsc.auth;

import com.wsc.common.tx.TransactionManager;
import com.wsc.security.PasswordHasher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.sql.DataSource;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuthServiceTest {

    private InMemoryUserAuthDao dao;
    private AtomicBoolean committedFlag;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        dao = new InMemoryUserAuthDao();
        committedFlag = new AtomicBoolean(false);
        TransactionManager txManager = new TransactionManager(fakeDataSource(committedFlag));
        authService = new AuthService(txManager, dao);
    }

    @Test
    void registersPlayerWithProfilePreferencesAuditAndBcryptHash() throws SQLException {
        AuthenticatedUser created = authService.register(
                "Trader_One",
                "Trader@Example.COM",
                "StrongPass#2026",
                "StrongPass#2026",
                "127.0.0.1");

        assertTrue(committedFlag.get());
        assertEquals(1L, created.userId());
        assertEquals("Trader_One", created.username());
        assertEquals("PLAYER", created.roleCode());

        UserAccount stored = dao.usersById.get(1L);
        assertEquals("trader@example.com", stored.email());
        assertEquals("ACTIVE", stored.status());
        assertNotEquals("StrongPass#2026", stored.passwordHash());
        assertTrue(PasswordHasher.verify("StrongPass#2026", stored.passwordHash()));
        assertTrue(dao.profilesCreated.contains(1L));
        assertTrue(dao.preferencesCreated.contains(1L));
        assertTrue(dao.auditActions.contains("USER_REGISTER:1:127.0.0.1"));
    }

    @Test
    void rejectsInvalidRegistrationInputs() {
        assertThrows(AuthValidationException.class,
                () -> authService.register("ab", "u@example.com", "StrongPass#1", "StrongPass#1", "127.0.0.1"));
        assertThrows(AuthValidationException.class,
                () -> authService.register("bad@name", "u@example.com", "StrongPass#1", "StrongPass#1", "127.0.0.1"));
        assertThrows(AuthValidationException.class,
                () -> authService.register("valid_user", "not-an-email", "StrongPass#1", "StrongPass#1", "127.0.0.1"));
        assertThrows(AuthValidationException.class,
                () -> authService.register("valid_user", "u@example.com", "short", "short", "127.0.0.1"));
        assertThrows(AuthValidationException.class,
                () -> authService.register("valid_user", "u@example.com", "StrongPass#1", "Different#2", "127.0.0.1"));
        assertTrue(dao.usersById.isEmpty());
    }

    @Test
    void rejectsDuplicateUsernameAndEmail() throws SQLException {
        authService.register("alpha_trader", "alpha@example.com", "StrongPass#1", "StrongPass#1", "127.0.0.1");

        assertThrows(DuplicateAccountException.class,
                () -> authService.register("ALPHA_TRADER", "other@example.com", "StrongPass#1", "StrongPass#1", "127.0.0.1"));
        assertThrows(DuplicateAccountException.class,
                () -> authService.register("beta_trader", "Alpha@Example.com", "StrongPass#1", "StrongPass#1", "127.0.0.1"));

        dao.throwIntegrityOnInsert = true;
        assertThrows(DuplicateAccountException.class,
                () -> authService.register("gamma_trader", "gamma@example.com", "StrongPass#1", "StrongPass#1", "127.0.0.1"));
    }

    @Test
    void authenticatesWithUsernameOrEmailAndReturnsGenericErrorsOnFailure() throws SQLException {
        authService.register("alpha_trader", "alpha@example.com", "StrongPass#1", "StrongPass#1", "127.0.0.1");

        AuthenticatedUser byUsername = authService.authenticate("ALPHA_TRADER", "StrongPass#1", "10.0.0.5");
        assertEquals("alpha_trader", byUsername.username());
        assertEquals("PLAYER", byUsername.roleCode());

        AuthenticatedUser byEmail = authService.authenticate("  Alpha@Example.com ", "StrongPass#1", "10.0.0.5");
        assertEquals(byUsername.userId(), byEmail.userId());
        assertTrue(dao.lastLoginUpdated.contains(byUsername.userId()));
        assertTrue(dao.loginAttempts.contains("alpha_trader:10.0.0.5:true"));
        assertTrue(dao.loginAttempts.contains("alpha@example.com:10.0.0.5:true"));

        AuthenticationException unknownUserEx = assertThrows(AuthenticationException.class,
                () -> authService.authenticate("nobody@example.com", "StrongPass#1", "10.0.0.9"));
        AuthenticationException wrongPassEx = assertThrows(AuthenticationException.class,
                () -> authService.authenticate("alpha_trader", "WrongPass#9", "10.0.0.9"));

        assertEquals(AuthService.GENERIC_LOGIN_ERROR, unknownUserEx.getMessage());
        assertEquals(AuthService.GENERIC_LOGIN_ERROR, wrongPassEx.getMessage());
        assertTrue(dao.loginAttempts.contains("nobody@example.com:10.0.0.9:false"));
        assertTrue(dao.loginAttempts.contains("alpha_trader:10.0.0.9:false"));

        dao.statusOverride = "SUSPENDED";
        AuthenticationException suspendedEx = assertThrows(AuthenticationException.class,
                () -> authService.authenticate("alpha_trader", "StrongPass#1", "10.0.0.9"));
        assertEquals(AuthService.GENERIC_LOGIN_ERROR, suspendedEx.getMessage());
    }

    private static DataSource fakeDataSource(AtomicBoolean committedFlag) {
        Connection conn = (Connection) Proxy.newProxyInstance(
                AuthServiceTest.class.getClassLoader(),
                new Class<?>[]{Connection.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getAutoCommit" -> false;
                    case "setAutoCommit" -> null;
                    case "commit" -> {
                        committedFlag.set(true);
                        yield null;
                    }
                    case "rollback", "close" -> null;
                    default -> throw new UnsupportedOperationException("Unexpected Connection call: " + method.getName());
                });
        return (DataSource) Proxy.newProxyInstance(
                AuthServiceTest.class.getClassLoader(),
                new Class<?>[]{DataSource.class},
                (proxy, method, args) -> {
                    if ("getConnection".equals(method.getName())) {
                        return conn;
                    }
                    throw new UnsupportedOperationException("Unexpected DataSource call: " + method.getName());
                });
    }

    private static final class InMemoryUserAuthDao extends UserAuthDao {
        long nextId = 1L;
        final Map<Long, UserAccount> usersById = new HashMap<>();
        final List<Long> profilesCreated = new ArrayList<>();
        final List<Long> preferencesCreated = new ArrayList<>();
        final List<Long> lastLoginUpdated = new ArrayList<>();
        final List<String> loginAttempts = new ArrayList<>();
        final List<String> auditActions = new ArrayList<>();
        String statusOverride;
        boolean throwIntegrityOnInsert;

        @Override
        public boolean existsByUsername(Connection conn, String username) {
            return usersById.values().stream()
                    .anyMatch(u -> u.username().equalsIgnoreCase(username));
        }

        @Override
        public boolean existsByEmail(Connection conn, String email) {
            return usersById.values().stream()
                    .anyMatch(u -> u.email().equalsIgnoreCase(email));
        }

        @Override
        public Optional<UserAccount> findByUsernameOrEmail(Connection conn, String normalizedIdentifier) {
            return usersById.values().stream()
                    .filter(u -> u.username().equalsIgnoreCase(normalizedIdentifier)
                            || u.email().equalsIgnoreCase(normalizedIdentifier))
                    .findFirst()
                    .map(u -> statusOverride != null
                            ? new UserAccount(u.id(), u.username(), u.email(), u.passwordHash(), u.roleCode(), statusOverride, u.lastLoginAt())
                            : u);
        }

        @Override
        public int resolveRoleId(Connection conn, String roleCode) {
            assertEquals("PLAYER", roleCode);
            return 1;
        }

        @Override
        public long insertUser(Connection conn, String username, String email, String passwordHash, int roleId)
                throws SQLException {
            if (throwIntegrityOnInsert) {
                throw new SQLIntegrityConstraintViolationException("Duplicate entry");
            }
            long id = nextId++;
            usersById.put(id, new UserAccount(id, username, email.toLowerCase(Locale.ROOT), passwordHash, "PLAYER", "ACTIVE", Instant.now()));
            return id;
        }

        @Override
        public void insertInvestorProfile(Connection conn, long userId, String displayName) {
            profilesCreated.add(userId);
        }

        @Override
        public void insertUserPreference(Connection conn, long userId) {
            preferencesCreated.add(userId);
        }

        @Override
        public void updateLastLogin(Connection conn, long userId) {
            lastLoginUpdated.add(userId);
        }

        @Override
        public void insertLoginAttempt(Connection conn, String identifier, String ipAddress, boolean success) {
            loginAttempts.add(identifier + ":" + ipAddress + ":" + success);
        }

        @Override
        public void insertAuditLog(
                Connection conn,
                Long userId,
                String action,
                String entityType,
                String entityId,
                String usernameDetail,
                String ipAddress) {
            auditActions.add(action + ":" + userId + ":" + ipAddress);
        }
    }
}

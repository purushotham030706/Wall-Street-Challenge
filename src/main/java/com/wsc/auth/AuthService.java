package com.wsc.auth;

import com.wsc.common.tx.TransactionManager;
import com.wsc.security.PasswordHasher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.util.Objects;
import java.util.Optional;

/**
 * Transactional authentication service handling registration, credential verification, and audit logging.
 */
public class AuthService {

    private static final Logger LOG = LoggerFactory.getLogger(AuthService.class);
    public static final String GENERIC_LOGIN_ERROR = "Invalid username/email or password.";
    private static final String ACTIVE_STATUS = "ACTIVE";

    private final TransactionManager txManager;
    private final UserAuthDao userDao;

    public AuthService(TransactionManager txManager) {
        this(txManager, new UserAuthDao());
    }

    public AuthService(TransactionManager txManager, UserAuthDao userDao) {
        this.txManager = Objects.requireNonNull(txManager, "txManager");
        this.userDao = Objects.requireNonNull(userDao, "userDao");
    }

    /**
     * Validates and creates a new PLAYER account, investor profile, and user preferences atomically.
     */
    public AuthenticatedUser register(
            String rawUsername,
            String rawEmail,
            String rawPassword,
            String confirmPassword,
            String clientIp) throws SQLException {
        String username = AuthValidator.validateUsername(rawUsername);
        String email = AuthValidator.validateEmail(rawEmail);
        AuthValidator.validateRegistrationPasswords(rawPassword, confirmPassword);
        String ip = AuthValidator.normalizeClientIp(clientIp);

        // Hash outside the DB transaction so expensive BCrypt work does not hold locks.
        String passwordHash = PasswordHasher.hash(rawPassword);

        try {
            return txManager.inTransaction(conn -> {
                if (userDao.existsByUsername(conn, username)) {
                    throw new DuplicateAccountException("Username is already taken.");
                }
                if (userDao.existsByEmail(conn, email)) {
                    throw new DuplicateAccountException("An account with that email already exists.");
                }

                int playerRoleId = userDao.resolveRoleId(conn, UserAuthDao.PLAYER_ROLE_CODE);
                long userId = userDao.insertUser(conn, username, email, passwordHash, playerRoleId);
                userDao.insertInvestorProfile(conn, userId, username);
                userDao.insertUserPreference(conn, userId);
                userDao.insertAuditLog(
                        conn,
                        userId,
                        "USER_REGISTER",
                        "app_user",
                        Long.toString(userId),
                        username,
                        ip);

                LOG.info("Registered new PLAYER account (user_id={})", userId);
                return new AuthenticatedUser(userId, username, UserAuthDao.PLAYER_ROLE_CODE);
            });
        } catch (SQLIntegrityConstraintViolationException ex) {
            throw new DuplicateAccountException("Username or email is already registered.", ex);
        }
    }

    /**
     * Verifies username/email and password with constant generic error messaging and login_attempt auditing.
     */
    public AuthenticatedUser authenticate(String rawIdentifier, String rawPassword, String clientIp)
            throws SQLException {
        String identifier = AuthValidator.normalizeIdentifier(rawIdentifier);
        String ip = AuthValidator.normalizeClientIp(clientIp);

        if (identifier.isEmpty() || rawPassword == null || rawPassword.isEmpty()) {
            PasswordHasher.verify("dummy-password", null);
            throw new AuthenticationException(GENERIC_LOGIN_ERROR);
        }

        record AuthAttemptResult(AuthenticatedUser user) {
        }

        AuthAttemptResult outcome = txManager.inTransaction(conn -> {
            Optional<UserAccount> maybeAccount = userDao.findByUsernameOrEmail(conn, identifier);
            String storedHash = maybeAccount.map(UserAccount::passwordHash).orElse(null);
            boolean passwordOk = PasswordHasher.verify(rawPassword, storedHash);

            if (maybeAccount.isEmpty() || !passwordOk) {
                userDao.insertLoginAttempt(conn, identifier, ip, false);
                return new AuthAttemptResult(null);
            }

            UserAccount account = maybeAccount.get();
            if (!ACTIVE_STATUS.equals(account.status())) {
                userDao.insertLoginAttempt(conn, identifier, ip, false);
                return new AuthAttemptResult(null);
            }

            userDao.updateLastLogin(conn, account.id());
            userDao.insertLoginAttempt(conn, identifier, ip, true);
            userDao.insertAuditLog(
                    conn,
                    account.id(),
                    "USER_LOGIN",
                    "app_user",
                    Long.toString(account.id()),
                    account.username(),
                    ip);

            return new AuthAttemptResult(
                    new AuthenticatedUser(account.id(), account.username(), account.roleCode()));
        });

        if (outcome.user() == null) {
            throw new AuthenticationException(GENERIC_LOGIN_ERROR);
        }

        LOG.info("Authenticated user_id={} (role={})", outcome.user().userId(), outcome.user().roleCode());
        return outcome.user();
    }

    /**
     * Persists a logout event cleanly; failures are logged rather than blocking session invalidation.
     */
    public void recordLogout(AuthenticatedUser user, String clientIp) {
        if (user == null) {
            return;
        }
        String ip = AuthValidator.normalizeClientIp(clientIp);
        try {
            txManager.inTransaction(conn -> {
                userDao.insertAuditLog(
                        conn,
                        user.userId(),
                        "USER_LOGOUT",
                        "app_user",
                        Long.toString(user.userId()),
                        user.username(),
                        ip);
                return null;
            });
        } catch (SQLException ex) {
            LOG.warn("Failed to record USER_LOGOUT audit for user_id={}: {}", user.userId(), ex.getMessage());
        }
    }
}

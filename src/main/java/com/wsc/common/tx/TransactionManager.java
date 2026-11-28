package com.wsc.common.tx;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Objects;

/**
 * Plain JDBC transaction manager with deadlock/lock-timeout retries.
 */
public final class TransactionManager {

    @FunctionalInterface
    public interface SqlWork<T> {
        T execute(Connection conn) throws SQLException;
    }

    private static final int MAX_ATTEMPTS = 3;
    private static final int MYSQL_ERR_DEADLOCK = 1213;
    private static final int MYSQL_ERR_LOCK_TIMEOUT = 1205;

    private final DataSource dataSource;

    public TransactionManager(DataSource dataSource) {
        this.dataSource = Objects.requireNonNull(dataSource, "dataSource");
    }

    public <T> T inTransaction(SqlWork<T> work) throws SQLException {
        Objects.requireNonNull(work, "work");
        SQLException lastException = null;

        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            try (Connection conn = dataSource.getConnection()) {
                boolean previousAutoCommit = conn.getAutoCommit();
                conn.setAutoCommit(false);
                try {
                    T result = work.execute(conn);
                    conn.commit();
                    return result;
                } catch (SQLException ex) {
                    rollbackQuietly(conn, ex);
                    if (isRetryable(ex) && attempt < MAX_ATTEMPTS) {
                        lastException = ex;
                        continue;
                    }
                    throw ex;
                } catch (RuntimeException | Error ex) {
                    rollbackQuietly(conn, ex);
                    throw ex;
                } finally {
                    try {
                        conn.setAutoCommit(previousAutoCommit);
                    } catch (SQLException ignored) {
                        // Connection is closing anyway.
                    }
                }
            }
        }
        throw lastException;
    }

    private static boolean isRetryable(SQLException ex) {
        int code = ex.getErrorCode();
        return code == MYSQL_ERR_DEADLOCK || code == MYSQL_ERR_LOCK_TIMEOUT;
    }

    private static void rollbackQuietly(Connection conn, Throwable primary) {
        try {
            conn.rollback();
        } catch (SQLException rollbackEx) {
            primary.addSuppressed(rollbackEx);
        }
    }
}

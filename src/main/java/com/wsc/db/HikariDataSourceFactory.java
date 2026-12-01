package com.wsc.db;

import com.wsc.config.DatabaseConfig;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import java.util.Objects;

/**
 * Factory for creating configured HikariCP connection pools from {@link DatabaseConfig.DbSettings}.
 */
public final class HikariDataSourceFactory {

    public static final String MYSQL_DRIVER_CLASS = "com.mysql.cj.jdbc.Driver";
    public static final int DEFAULT_MAX_POOL_SIZE = 10;
    public static final int DEFAULT_MIN_IDLE = 2;
    public static final long DEFAULT_CONNECTION_TIMEOUT_MS = 10_000L;
    public static final long DEFAULT_IDLE_TIMEOUT_MS = 300_000L;
    public static final long DEFAULT_MAX_LIFETIME_MS = 1_800_000L;
    public static final long FAIL_FAST_TIMEOUT_MS = 5_000L;

    private HikariDataSourceFactory() {
    }

    /**
     * Builds a HikariCP configuration without storing plaintext secrets outside the pool config.
     */
    public static HikariConfig buildConfig(DatabaseConfig.DbSettings settings, boolean failFast) {
        Objects.requireNonNull(settings, "settings");

        HikariConfig config = new HikariConfig();
        config.setPoolName("wsc-hikari-" + settings.profile());
        config.setDriverClassName(MYSQL_DRIVER_CLASS);
        config.setJdbcUrl(settings.jdbcUrl());
        config.setUsername(settings.username());
        config.setPassword(settings.password());

        config.setMaximumPoolSize(DEFAULT_MAX_POOL_SIZE);
        config.setMinimumIdle(DEFAULT_MIN_IDLE);
        config.setConnectionTimeout(DEFAULT_CONNECTION_TIMEOUT_MS);
        config.setIdleTimeout(DEFAULT_IDLE_TIMEOUT_MS);
        config.setMaxLifetime(DEFAULT_MAX_LIFETIME_MS);
        config.setInitializationFailTimeout(failFast ? FAIL_FAST_TIMEOUT_MS : -1L);

        config.addDataSourceProperty("cachePrepStmts", "true");
        config.addDataSourceProperty("prepStmtCacheSize", "250");
        config.addDataSourceProperty("prepStmtCacheSqlLimit", "2048");
        return config;
    }

    /**
     * Creates a fail-fast {@link HikariDataSource} for runtime application startup.
     */
    public static HikariDataSource create(DatabaseConfig.DbSettings settings) {
        return create(settings, true);
    }

    /**
     * Creates a {@link HikariDataSource} with selectable fail-fast pool initialization.
     */
    public static HikariDataSource create(DatabaseConfig.DbSettings settings, boolean failFast) {
        return new HikariDataSource(buildConfig(settings, failFast));
    }
}

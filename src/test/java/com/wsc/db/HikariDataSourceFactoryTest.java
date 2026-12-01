package com.wsc.db;

import com.wsc.config.DatabaseConfig;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HikariDataSourceFactoryTest {

    @Test
    void buildsHikariConfigWithExpectedPoolSettings() {
        var settings = new DatabaseConfig.DbSettings(
                "development",
                "jdbc:mysql://localhost:3306/wsc?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC",
                "wsc_app",
                "SecretDevPass#2026"
        );

        HikariConfig config = HikariDataSourceFactory.buildConfig(settings, true);

        assertEquals("wsc-hikari-development", config.getPoolName());
        assertEquals(HikariDataSourceFactory.MYSQL_DRIVER_CLASS, config.getDriverClassName());
        assertEquals(settings.jdbcUrl(), config.getJdbcUrl());
        assertEquals("wsc_app", config.getUsername());
        assertEquals(HikariDataSourceFactory.DEFAULT_MAX_POOL_SIZE, config.getMaximumPoolSize());
        assertEquals(HikariDataSourceFactory.DEFAULT_MIN_IDLE, config.getMinimumIdle());
        assertEquals(HikariDataSourceFactory.FAIL_FAST_TIMEOUT_MS, config.getInitializationFailTimeout());
        assertEquals("true", config.getDataSourceProperties().getProperty("cachePrepStmts"));
    }

    @Test
    void createsAndCleanlyClosesHikariDataSource() {
        var settings = new DatabaseConfig.DbSettings(
                "development",
                "jdbc:mysql://localhost:3306/wsc?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC",
                "wsc_app",
                "SecretDevPass#2026"
        );

        try (HikariDataSource ds = HikariDataSourceFactory.create(settings, false)) {
            assertFalse(ds.isClosed());
            assertEquals("wsc-hikari-development", ds.getPoolName());
            assertEquals(-1L, ds.getInitializationFailTimeout());
            ds.close();
            assertTrue(ds.isClosed());
        }
    }

    @Test
    void rejectsNullSettings() {
        assertThrows(NullPointerException.class, () -> HikariDataSourceFactory.buildConfig(null, true));
    }
}

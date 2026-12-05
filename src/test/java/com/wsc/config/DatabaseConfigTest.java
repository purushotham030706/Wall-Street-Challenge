package com.wsc.config;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DatabaseConfigTest {

    @Test
    void loadsDevelopmentAndTestConfigsFromEnvironmentWithoutLeakingPasswords() {
        Map<String, String> env = Map.of(
                DatabaseConfig.ENV_DEV_URL, "jdbc:mysql://localhost:3306/wsc?serverTimezone=UTC",
                DatabaseConfig.ENV_DEV_USER, "wsc_app",
                DatabaseConfig.ENV_DEV_PASSWORD, "DevSecret#123",
                DatabaseConfig.ENV_TEST_URL, "jdbc:mysql://localhost:3306/wsc_test?serverTimezone=UTC",
                DatabaseConfig.ENV_TEST_USER, "wsc_test_user",
                DatabaseConfig.ENV_TEST_PASSWORD, "TestSecret#456"
        );
        DatabaseConfig cfg = new DatabaseConfig(env::get);

        var dev = cfg.loadDevelopment();
        assertEquals("development", dev.profile());
        assertEquals("wsc_app", dev.username());
        assertFalse(dev.toString().contains("DevSecret#123"));

        var test = cfg.loadTest();
        assertEquals("test", test.profile());
        assertEquals("wsc_test_user", test.username());
        assertFalse(test.toString().contains("TestSecret#456"));
        assertTrue(cfg.loadTestIfConfigured().isPresent());
    }

    @Test
    void rejectsPointingTestConfigAtDevelopmentDatabaseWsc() {
        Map<String, String> env = Map.of(
                DatabaseConfig.ENV_TEST_URL, "jdbc:mysql://localhost:3306/wsc?serverTimezone=UTC",
                DatabaseConfig.ENV_TEST_USER, "wsc_test_user",
                DatabaseConfig.ENV_TEST_PASSWORD, "TestSecret#456"
        );
        DatabaseConfig cfg = new DatabaseConfig(env::get);
        assertThrows(IllegalStateException.class, cfg::loadTest);
        assertThrows(IllegalStateException.class, cfg::loadTestIfConfigured);

        Map<String, String> upperEnv = Map.of(
                DatabaseConfig.ENV_TEST_URL, "jdbc:mysql://localhost:3306/WSC",
                DatabaseConfig.ENV_TEST_USER, "wsc_test_user",
                DatabaseConfig.ENV_TEST_PASSWORD, "TestSecret#456"
        );
        assertThrows(IllegalStateException.class, () -> new DatabaseConfig(upperEnv::get).loadTest());
    }

    @Test
    void missingTestCredentialsNeverFallBackToDevOrRoot() {
        Map<String, String> devOnlyEnv = Map.of(
                DatabaseConfig.ENV_DEV_URL, "jdbc:mysql://localhost:3306/wsc?serverTimezone=UTC",
                DatabaseConfig.ENV_DEV_USER, "root",
                DatabaseConfig.ENV_DEV_PASSWORD, "DevSecret#123"
        );
        DatabaseConfig devOnlyCfg = new DatabaseConfig(devOnlyEnv::get);
        assertTrue(devOnlyCfg.loadTestIfConfigured().isEmpty());
        assertThrows(IllegalStateException.class, devOnlyCfg::loadTest);

        Map<String, String> partialTestEnv = Map.of(
                DatabaseConfig.ENV_DEV_URL, "jdbc:mysql://localhost:3306/wsc",
                DatabaseConfig.ENV_DEV_USER, "root",
                DatabaseConfig.ENV_DEV_PASSWORD, "DevSecret#123",
                DatabaseConfig.ENV_TEST_URL, "jdbc:mysql://localhost:3306/wsc_test"
        );
        DatabaseConfig partialCfg = new DatabaseConfig(partialTestEnv::get);
        assertThrows(IllegalStateException.class, partialCfg::loadTest);
        assertThrows(IllegalStateException.class, partialCfg::loadTestIfConfigured);
    }

    @Test
    void rejectsInvalidOrUnexpectedDatabaseUrls() {
        for (String badUrl : new String[]{
                "jdbc:postgresql://localhost:5432/wsc_test",
                "jdbc:mysql:///wsc_test",
                "jdbc:mysql://localhost:3306",
                "jdbc:mysql://localhost:3306/",
                "jdbc:mysql://localhost:3306/wsc-test",
                "jdbc:mysql://localhost:3306/mysql"
        }) {
            Map<String, String> env = Map.of(
                    DatabaseConfig.ENV_TEST_URL, badUrl,
                    DatabaseConfig.ENV_TEST_USER, "wsc_test_user",
                    DatabaseConfig.ENV_TEST_PASSWORD, "TestSecret#456"
            );
            DatabaseConfig cfg = new DatabaseConfig(env::get);
            assertThrows(IllegalArgumentException.class, cfg::loadTest, "Expected failure for URL: " + badUrl);
        }
    }
}

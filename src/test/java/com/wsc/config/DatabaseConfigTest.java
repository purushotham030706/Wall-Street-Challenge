package com.wsc.config;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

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
    }

    @Test
    void rejectsPointingTestConfigAtDevelopmentDatabaseWsc() {
        Map<String, String> env = Map.of(
                DatabaseConfig.ENV_TEST_URL, "jdbc:mysql://localhost:3306/wsc?serverTimezone=UTC",
                DatabaseConfig.ENV_TEST_USER, "root",
                DatabaseConfig.ENV_TEST_PASSWORD, "TestSecret#456"
        );
        DatabaseConfig cfg = new DatabaseConfig(env::get);
        assertThrows(IllegalStateException.class, cfg::loadTest);
    }

    @Test
    void rejectsMissingRequiredEnvVariables() {
        DatabaseConfig cfg = new DatabaseConfig(Map.<String, String>of()::get);
        assertThrows(IllegalStateException.class, cfg::loadDevelopment);
    }
}

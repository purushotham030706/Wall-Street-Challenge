package com.wsc.config;

import java.util.Objects;
import java.util.function.UnaryOperator;

/**
 * Environment-variable-based database configuration for development and test targets.
 * Passwords are never hardcoded, stored in repository files, or printed by toString().
 */
public final class DatabaseConfig {

    public static final String ENV_DEV_URL = "WSC_DB_URL";
    public static final String ENV_DEV_USER = "WSC_DB_USER";
    public static final String ENV_DEV_PASSWORD = "WSC_DB_PASSWORD";

    public static final String ENV_TEST_URL = "WSC_TEST_DB_URL";
    public static final String ENV_TEST_USER = "WSC_TEST_DB_USER";
    public static final String ENV_TEST_PASSWORD = "WSC_TEST_DB_PASSWORD";

    public record DbSettings(String profile, String jdbcUrl, String username, String password) {
        @Override
        public String toString() {
            return "DbSettings[profile=" + profile
                    + ", jdbcUrl=" + jdbcUrl
                    + ", username=" + username
                    + ", password=<REDACTED>]";
        }
    }

    private final UnaryOperator<String> envLookup;

    public DatabaseConfig() {
        this(System::getenv);
    }

    public DatabaseConfig(UnaryOperator<String> envLookup) {
        this.envLookup = Objects.requireNonNull(envLookup, "envLookup");
    }

    public DbSettings loadDevelopment() {
        return load("development", ENV_DEV_URL, ENV_DEV_USER, ENV_DEV_PASSWORD);
    }

    public DbSettings loadTest() {
        DbSettings settings = load("test", ENV_TEST_URL, ENV_TEST_USER, ENV_TEST_PASSWORD);
        String path = extractDatabaseName(settings.jdbcUrl());
        if ("wsc".equalsIgnoreCase(path)) {
            throw new IllegalStateException(
                    "Refusing to run test configuration against production/development database 'wsc'; "
                            + "use an isolated schema such as 'wsc_test' or 'wsc_verification'.");
        }
        return settings;
    }

    private DbSettings load(String profile, String urlKey, String userKey, String passwordKey) {
        String url = requireEnv(urlKey);
        if (!url.startsWith("jdbc:mysql://")) {
            throw new IllegalArgumentException(urlKey + " must start with 'jdbc:mysql://'");
        }
        String user = requireEnv(userKey);
        String password = requireEnv(passwordKey);
        return new DbSettings(profile, url, user, password);
    }

    private String requireEnv(String key) {
        String value = envLookup.apply(key);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Missing required environment variable: " + key);
        }
        return value.trim();
    }

    static String extractDatabaseName(String jdbcUrl) {
        int schemeEnd = jdbcUrl.indexOf("://");
        if (schemeEnd < 0) {
            return "";
        }
        int slash = jdbcUrl.indexOf('/', schemeEnd + 3);
        if (slash < 0 || slash == jdbcUrl.length() - 1) {
            return "";
        }
        int query = jdbcUrl.indexOf('?', slash + 1);
        return (query < 0 ? jdbcUrl.substring(slash + 1) : jdbcUrl.substring(slash + 1, query)).trim();
    }
}

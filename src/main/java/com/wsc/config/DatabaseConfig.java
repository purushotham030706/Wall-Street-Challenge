package com.wsc.config;

import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.UnaryOperator;
import java.util.regex.Pattern;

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

    private static final Pattern DB_NAME_PATTERN = Pattern.compile("^[A-Za-z0-9_]+$");
    private static final Set<String> RESERVED_SYSTEM_SCHEMAS = Set.of(
            "mysql", "sys", "information_schema", "performance_schema"
    );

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
        String dbName = extractDatabaseName(settings.jdbcUrl());
        if ("wsc".equalsIgnoreCase(dbName)) {
            throw new IllegalStateException(
                    "Refusing to run test configuration against production/development database 'wsc'; "
                            + "use an isolated schema such as 'wsc_test' or 'wsc_verification'.");
        }
        return settings;
    }

    /**
     * Returns empty when no WSC_TEST_DB_* variable is set so integration tests can skip cleanly.
     * If any WSC_TEST_DB_* variable is set, full loadTest() validation runs and rejects partial,
     * invalid, or development ('wsc') configurations without falling back to dev or root credentials.
     */
    public Optional<DbSettings> loadTestIfConfigured() {
        boolean anySet = !isBlank(envLookup.apply(ENV_TEST_URL))
                || !isBlank(envLookup.apply(ENV_TEST_USER))
                || !isBlank(envLookup.apply(ENV_TEST_PASSWORD));
        if (!anySet) {
            return Optional.empty();
        }
        return Optional.of(loadTest());
    }

    private DbSettings load(String profile, String urlKey, String userKey, String passwordKey) {
        String url = requireEnv(urlKey);
        if (!url.startsWith("jdbc:mysql://")) {
            throw new IllegalArgumentException(urlKey + " must start with 'jdbc:mysql://'");
        }
        String hostPart = extractHostPart(url);
        if (hostPart.isEmpty()) {
            throw new IllegalArgumentException(urlKey + " must include a valid MySQL host");
        }
        String dbName = extractDatabaseName(url);
        if (!DB_NAME_PATTERN.matcher(dbName).matches()) {
            throw new IllegalArgumentException(urlKey + " must specify a valid target database name");
        }
        if (RESERVED_SYSTEM_SCHEMAS.contains(dbName.toLowerCase())) {
            throw new IllegalArgumentException(urlKey + " cannot target MySQL system schema '" + dbName + "'");
        }
        String user = requireEnv(userKey);
        String password = requireEnv(passwordKey);
        return new DbSettings(profile, url, user, password);
    }

    private String requireEnv(String key) {
        String value = envLookup.apply(key);
        if (isBlank(value)) {
            throw new IllegalStateException("Missing required environment variable: " + key);
        }
        return value.trim();
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    static String extractHostPart(String jdbcUrl) {
        int schemeEnd = jdbcUrl.indexOf("://");
        if (schemeEnd < 0) {
            return "";
        }
        int slash = jdbcUrl.indexOf('/', schemeEnd + 3);
        if (slash < 0) {
            return "";
        }
        return jdbcUrl.substring(schemeEnd + 3, slash).trim();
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

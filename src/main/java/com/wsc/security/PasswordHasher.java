package com.wsc.security;

import org.mindrot.jbcrypt.BCrypt;

import java.nio.charset.StandardCharsets;
import java.util.Objects;

/**
 * BCrypt password hashing utility (cost 12, enforcing 8..72 UTF-8 byte bounds).
 * Never logs raw passwords or derived hashes.
 */
public final class PasswordHasher {

    public static final int BCRYPT_COST = 12;
    public static final int MIN_PASSWORD_BYTES = 8;
    public static final int MAX_PASSWORD_BYTES = 72;

    // Precomputed dummy BCrypt hash used when a user is missing to equalize verification timing.
    private static final String DUMMY_HASH =
            "$2a$12$C6UzMDM.H6dfI/f/IKxGhu5r5s2gG5dH9m2V0vE6R3g6w1o1uQm7K";

    private PasswordHasher() {
    }

    public static String hash(String rawPassword) {
        validatePasswordLength(rawPassword);
        return BCrypt.hashpw(rawPassword, BCrypt.gensalt(BCRYPT_COST));
    }

    public static boolean verify(String rawPassword, String storedHash) {
        if (rawPassword == null || rawPassword.isEmpty() || storedHash == null || storedHash.isEmpty()) {
            BCrypt.checkpw("dummy-password", DUMMY_HASH);
            return false;
        }
        return BCrypt.checkpw(rawPassword, storedHash);
    }

    public static void validatePasswordLength(String rawPassword) {
        Objects.requireNonNull(rawPassword, "Password must not be null");
        int byteLen = rawPassword.getBytes(StandardCharsets.UTF_8).length;
        if (byteLen < MIN_PASSWORD_BYTES || byteLen > MAX_PASSWORD_BYTES) {
            throw new IllegalArgumentException(
                    "Password must be between " + MIN_PASSWORD_BYTES + " and " + MAX_PASSWORD_BYTES + " UTF-8 bytes");
        }
    }
}

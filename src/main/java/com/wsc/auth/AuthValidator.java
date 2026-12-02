package com.wsc.auth;

import com.wsc.security.PasswordHasher;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Server-side validation and normalization helpers for authentication inputs.
 */
public final class AuthValidator {

    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[A-Za-z0-9_.-]{3,30}$");
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final int MAX_EMAIL_LENGTH = 254;
    private static final int MAX_IP_LENGTH = 45;

    private AuthValidator() {
    }

    public static String validateUsername(String rawUsername) {
        if (rawUsername == null || rawUsername.isBlank()) {
            throw new AuthValidationException("Username is required.");
        }
        String trimmed = rawUsername.trim();
        if (!USERNAME_PATTERN.matcher(trimmed).matches()) {
            throw new AuthValidationException(
                    "Username must be 3-30 characters using letters, digits, '.', '_' or '-'.");
        }
        return trimmed;
    }

    public static String validateEmail(String rawEmail) {
        if (rawEmail == null || rawEmail.isBlank()) {
            throw new AuthValidationException("Email address is required.");
        }
        String normalized = rawEmail.trim().toLowerCase(Locale.ROOT);
        if (normalized.length() > MAX_EMAIL_LENGTH || !EMAIL_PATTERN.matcher(normalized).matches()) {
            throw new AuthValidationException("Enter a valid email address (max 254 characters).");
        }
        return normalized;
    }

    public static void validateRegistrationPasswords(String password, String confirmPassword) {
        if (password == null || password.isEmpty()) {
            throw new AuthValidationException("Password is required.");
        }
        try {
            PasswordHasher.validatePasswordLength(password);
        } catch (IllegalArgumentException ex) {
            throw new AuthValidationException(ex.getMessage());
        }
        if (confirmPassword == null || !password.equals(confirmPassword)) {
            throw new AuthValidationException("Password and confirmation do not match.");
        }
    }

    public static String normalizeIdentifier(String rawIdentifier) {
        if (rawIdentifier == null) {
            return "";
        }
        String normalized = rawIdentifier.trim().toLowerCase(Locale.ROOT);
        return normalized.length() > MAX_EMAIL_LENGTH ? normalized.substring(0, MAX_EMAIL_LENGTH) : normalized;
    }

    public static String normalizeClientIp(String rawIp) {
        if (rawIp == null || rawIp.isBlank()) {
            return "unknown";
        }
        String trimmed = rawIp.trim();
        return trimmed.length() > MAX_IP_LENGTH ? trimmed.substring(0, MAX_IP_LENGTH) : trimmed;
    }
}

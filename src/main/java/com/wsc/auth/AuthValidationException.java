package com.wsc.auth;

/**
 * Thrown when registration or login input fails server-side validation.
 */
public class AuthValidationException extends RuntimeException {
    public AuthValidationException(String message) {
        super(message);
    }
}

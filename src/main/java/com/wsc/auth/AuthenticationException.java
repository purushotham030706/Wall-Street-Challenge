package com.wsc.auth;

/**
 * Thrown when authentication fails (invalid credentials or non-active account).
 */
public class AuthenticationException extends RuntimeException {
    public AuthenticationException(String message) {
        super(message);
    }
}

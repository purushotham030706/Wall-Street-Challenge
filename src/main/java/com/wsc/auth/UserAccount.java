package com.wsc.auth;

import java.time.Instant;

/**
 * Stored account record loaded from app_user joined with role.
 */
public record UserAccount(
        long id,
        String username,
        String email,
        String passwordHash,
        String roleCode,
        String status,
        Instant lastLoginAt) {

    @Override
    public String toString() {
        return "UserAccount[id=" + id
                + ", username=" + username
                + ", roleCode=" + roleCode
                + ", status=" + status
                + ", passwordHash=<REDACTED>]";
    }
}

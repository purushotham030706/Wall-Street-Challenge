package com.wsc.auth;

import java.io.Serial;
import java.io.Serializable;
import java.util.Objects;

/**
 * Minimal immutable user identity stored in HttpSession after authentication.
 */
public record AuthenticatedUser(long userId, String username, String roleCode) implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    public AuthenticatedUser {
        if (userId <= 0) {
            throw new IllegalArgumentException("userId must be positive");
        }
        Objects.requireNonNull(username, "username");
        Objects.requireNonNull(roleCode, "roleCode");
    }

    public long getUserId() {
        return userId;
    }

    public String getUsername() {
        return username;
    }

    public String getRoleCode() {
        return roleCode;
    }
}

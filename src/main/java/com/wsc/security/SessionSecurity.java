package com.wsc.security;

import com.wsc.auth.AuthenticatedUser;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import java.util.Objects;

/**
 * Session lifecycle utilities preventing session fixation and limiting stored identity fields.
 */
public final class SessionSecurity {

    public static final String AUTH_USER_ATTR = "wsc.authUser";
    public static final String FLASH_SUCCESS_ATTR = "wsc.flashSuccess";
    public static final String FLASH_ERROR_ATTR = "wsc.flashError";

    private SessionSecurity() {
    }

    public static AuthenticatedUser getAuthenticatedUser(HttpServletRequest req) {
        if (req == null) {
            return null;
        }
        HttpSession session = req.getSession(false);
        if (session == null) {
            return null;
        }
        Object attr = session.getAttribute(AUTH_USER_ATTR);
        return attr instanceof AuthenticatedUser user ? user : null;
    }

    /**
     * Rotates the HTTP session to prevent session fixation, stores minimal user identity,
     * and rotates the session CSRF token.
     */
    public static HttpSession establishAuthenticatedSession(HttpServletRequest req, AuthenticatedUser user) {
        Objects.requireNonNull(req, "req");
        Objects.requireNonNull(user, "user");

        HttpSession existing = req.getSession(false);
        if (existing != null) {
            existing.invalidate();
        }
        HttpSession fresh = req.getSession(true);
        fresh.setAttribute(AUTH_USER_ATTR, user);
        CsrfTokenManager.rotateToken(fresh);
        return fresh;
    }

    public static void invalidateSession(HttpServletRequest req) {
        if (req == null) {
            return;
        }
        HttpSession session = req.getSession(false);
        if (session != null) {
            session.invalidate();
        }
    }

    public static void setFlashSuccess(HttpServletRequest req, String message) {
        if (req != null && message != null) {
            req.getSession(true).setAttribute(FLASH_SUCCESS_ATTR, message);
        }
    }

    public static void setFlashError(HttpServletRequest req, String message) {
        if (req != null && message != null) {
            req.getSession(true).setAttribute(FLASH_ERROR_ATTR, message);
        }
    }

    public static String consumeFlashSuccess(HttpServletRequest req) {
        return consumeFlash(req, FLASH_SUCCESS_ATTR);
    }

    public static String consumeFlashError(HttpServletRequest req) {
        return consumeFlash(req, FLASH_ERROR_ATTR);
    }

    private static String consumeFlash(HttpServletRequest req, String attrName) {
        if (req == null) {
            return null;
        }
        HttpSession session = req.getSession(false);
        if (session == null) {
            return null;
        }
        Object val = session.getAttribute(attrName);
        if (val instanceof String msg) {
            session.removeAttribute(attrName);
            return msg;
        }
        return null;
    }
}

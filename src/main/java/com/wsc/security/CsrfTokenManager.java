package com.wsc.security;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Objects;

/**
 * Generates and verifies session-bound CSRF tokens using constant-time comparison.
 */
public final class CsrfTokenManager {

    public static final String SESSION_ATTR = "wsc.csrfToken";
    public static final String REQUEST_ATTR = "csrfToken";
    public static final String FORM_PARAM = "_csrf";
    public static final String HEADER_NAME = "X-CSRF-Token";

    private static final int TOKEN_BYTES = 32;
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Base64.Encoder ENCODER = Base64.getUrlEncoder().withoutPadding();

    private CsrfTokenManager() {
    }

    public static String getOrCreateToken(HttpSession session) {
        Objects.requireNonNull(session, "session");
        Object existing = session.getAttribute(SESSION_ATTR);
        if (existing instanceof String token && !token.isBlank()) {
            return token;
        }
        return rotateToken(session);
    }

    public static String rotateToken(HttpSession session) {
        Objects.requireNonNull(session, "session");
        byte[] bytes = new byte[TOKEN_BYTES];
        RANDOM.nextBytes(bytes);
        String token = ENCODER.encodeToString(bytes);
        session.setAttribute(SESSION_ATTR, token);
        return token;
    }

    public static boolean isValid(HttpServletRequest req) {
        if (req == null) {
            return false;
        }
        HttpSession session = req.getSession(false);
        if (session == null) {
            return false;
        }
        Object expectedAttr = session.getAttribute(SESSION_ATTR);
        if (!(expectedAttr instanceof String expected) || expected.isBlank()) {
            return false;
        }

        String submitted = req.getParameter(FORM_PARAM);
        if (submitted == null || submitted.isBlank()) {
            submitted = req.getHeader(HEADER_NAME);
        }
        if (submitted == null || submitted.isBlank()) {
            return false;
        }

        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                submitted.trim().getBytes(StandardCharsets.UTF_8));
    }
}

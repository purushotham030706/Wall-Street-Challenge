package com.wsc.web;

import javax.servlet.Filter;
import javax.servlet.FilterChain;
import javax.servlet.FilterConfig;
import javax.servlet.ServletException;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpServletResponseWrapper;
import java.io.IOException;
import java.util.Locale;

/**
 * Applies HTTP security headers and ensures HTTPS responses enforce the Secure attribute
 * and SameSite=Lax on Set-Cookie headers.
 */
public class SecurityHeadersFilter implements Filter {

    @Override
    public void init(FilterConfig filterConfig) {
    }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        if (!(request instanceof HttpServletRequest req) || !(response instanceof HttpServletResponse resp)) {
            chain.doFilter(request, response);
            return;
        }

        resp.setHeader("X-Content-Type-Options", "nosniff");
        resp.setHeader("X-Frame-Options", "DENY");
        resp.setHeader("Referrer-Policy", "strict-origin-when-cross-origin");
        resp.setHeader("Cache-Control", "no-store, no-cache, must-revalidate");
        resp.setHeader("Pragma", "no-cache");

        HttpServletResponse wrappedResp = new CookieHardeningResponseWrapper(resp, isHttpsRequest(req));
        chain.doFilter(req, wrappedResp);
    }

    @Override
    public void destroy() {
    }

    static boolean isHttpsRequest(HttpServletRequest req) {
        if (req.isSecure()) {
            return true;
        }
        String forwardedProto = req.getHeader("X-Forwarded-Proto");
        return forwardedProto != null && "https".equalsIgnoreCase(forwardedProto.trim());
    }

    static String hardenSetCookieHeader(String headerValue, boolean secureTransport) {
        if (headerValue == null || headerValue.isBlank()) {
            return headerValue;
        }
        String lower = headerValue.toLowerCase(Locale.ROOT);
        StringBuilder updated = new StringBuilder(headerValue);
        if (!lower.contains("httponly")) {
            updated.append("; HttpOnly");
        }
        if (secureTransport && !lower.contains("; secure") && !lower.endsWith("secure")) {
            updated.append("; Secure");
        }
        if (!lower.contains("samesite=")) {
            updated.append("; SameSite=Lax");
        }
        return updated.toString();
    }

    private static final class CookieHardeningResponseWrapper extends HttpServletResponseWrapper {
        private final boolean secureTransport;

        private CookieHardeningResponseWrapper(HttpServletResponse response, boolean secureTransport) {
            super(response);
            this.secureTransport = secureTransport;
        }

        @Override
        public void addHeader(String name, String value) {
            if ("Set-Cookie".equalsIgnoreCase(name)) {
                super.addHeader(name, hardenSetCookieHeader(value, secureTransport));
            } else {
                super.addHeader(name, value);
            }
        }

        @Override
        public void setHeader(String name, String value) {
            if ("Set-Cookie".equalsIgnoreCase(name)) {
                super.setHeader(name, hardenSetCookieHeader(value, secureTransport));
            } else {
                super.setHeader(name, value);
            }
        }
    }
}

package com.wsc.web;

import com.wsc.auth.AuthenticatedUser;
import com.wsc.security.SessionSecurity;

import javax.servlet.Filter;
import javax.servlet.FilterChain;
import javax.servlet.FilterConfig;
import javax.servlet.ServletException;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * Protects /app/* routes from unauthenticated access and redirects authenticated users
 * away from guest-only routes (/login, /register).
 */
public class AuthFilter implements Filter {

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

        String path = extractApplicationPath(req);
        AuthenticatedUser user = SessionSecurity.getAuthenticatedUser(req);

        if (isProtectedAppPath(path) && user == null) {
            resp.sendRedirect(req.getContextPath() + "/login");
            return;
        }

        if (isGuestOnlyPath(path) && user != null) {
            resp.sendRedirect(req.getContextPath() + "/app/home");
            return;
        }

        chain.doFilter(req, resp);
    }

    @Override
    public void destroy() {
    }

    static String extractApplicationPath(HttpServletRequest req) {
        String uri = req.getRequestURI();
        String ctx = req.getContextPath();
        if (uri == null) {
            return "";
        }
        if (ctx != null && !ctx.isEmpty() && uri.startsWith(ctx)) {
            return uri.substring(ctx.length());
        }
        return uri;
    }

    private static boolean isProtectedAppPath(String path) {
        return "/app".equals(path) || path.startsWith("/app/");
    }

    private static boolean isGuestOnlyPath(String path) {
        return "/login".equals(path) || "/register".equals(path);
    }
}

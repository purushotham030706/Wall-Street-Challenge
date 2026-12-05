package com.wsc.web;

import com.wsc.auth.AuthService;
import com.wsc.security.CsrfTokenManager;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.IOException;
import java.util.Objects;

/**
 * Shared servlet utilities for resolving application services, preparing CSRF form tokens,
 * and forwarding cleanly to presentation JSPs.
 */
abstract class BaseWebServlet extends HttpServlet {

    private static final String JSP_PREFIX = "/WEB-INF/jsp/";
    private final AuthService injectedAuthService;

    protected BaseWebServlet() {
        this.injectedAuthService = null;
    }

    protected BaseWebServlet(AuthService injectedAuthService) {
        this.injectedAuthService = Objects.requireNonNull(injectedAuthService, "injectedAuthService");
    }

    protected AuthService resolveAuthService(HttpServletRequest req) {
        if (injectedAuthService != null) {
            return injectedAuthService;
        }
        return AppServices.from(req.getServletContext()).authService();
    }

    protected void ensureCsrfToken(HttpServletRequest req) {
        HttpSession session = req.getSession(true);
        String token = CsrfTokenManager.getOrCreateToken(session);
        req.setAttribute(CsrfTokenManager.REQUEST_ATTR, token);
    }

    protected void forwardJsp(HttpServletRequest req, HttpServletResponse resp, String jspName)
            throws ServletException, IOException {
        req.getRequestDispatcher(JSP_PREFIX + jspName).forward(req, resp);
    }

    protected void redirect(HttpServletRequest req, HttpServletResponse resp, String path) throws IOException {
        resp.sendRedirect(req.getContextPath() + path);
    }
}

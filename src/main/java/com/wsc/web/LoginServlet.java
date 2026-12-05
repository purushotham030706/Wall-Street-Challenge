package com.wsc.web;

import com.wsc.auth.AuthService;
import com.wsc.auth.AuthenticatedUser;
import com.wsc.auth.AuthenticationException;
import com.wsc.security.SessionSecurity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.sql.SQLException;

/**
 * Handles trader/admin sign-in at /login using username or email.
 */
@WebServlet("/login")
public class LoginServlet extends BaseWebServlet {

    private static final Logger LOG = LoggerFactory.getLogger(LoginServlet.class);

    public LoginServlet() {
        super();
    }

    public LoginServlet(AuthService authService) {
        super(authService);
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        ensureCsrfToken(req);

        String flashSuccess = SessionSecurity.consumeFlashSuccess(req);
        if (flashSuccess != null) {
            req.setAttribute("successMessage", flashSuccess);
        } else if ("1".equals(req.getParameter("loggedOut"))) {
            req.setAttribute("successMessage", "You have been signed out.");
        }

        String flashError = SessionSecurity.consumeFlashError(req);
        if (flashError != null) {
            req.setAttribute("errorMessage", flashError);
        }

        forwardJsp(req, resp, "login.jsp");
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String identifier = req.getParameter("identifier");
        String password = req.getParameter("password");

        try {
            AuthService authService = resolveAuthService(req);
            AuthenticatedUser user = authService.authenticate(identifier, password, req.getRemoteAddr());
            SessionSecurity.establishAuthenticatedSession(req, user);
            redirect(req, resp, "/app/home");
        } catch (AuthenticationException ex) {
            resp.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            req.setAttribute("identifierValue", identifier != null ? identifier.trim() : "");
            req.setAttribute("errorMessage", ex.getMessage());
            ensureCsrfToken(req);
            forwardJsp(req, resp, "login.jsp");
        } catch (SQLException ex) {
            LOG.error("Database failure during login: {}", ex.getMessage());
            resp.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            req.setAttribute("identifierValue", identifier != null ? identifier.trim() : "");
            req.setAttribute("errorMessage", "Unable to sign in right now. Please try again.");
            ensureCsrfToken(req);
            forwardJsp(req, resp, "login.jsp");
        }
    }
}

package com.wsc.web;

import com.wsc.auth.AuthService;
import com.wsc.auth.AuthValidationException;
import com.wsc.auth.DuplicateAccountException;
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
 * Handles player registration at /register.
 */
@WebServlet("/register")
public class RegisterServlet extends BaseWebServlet {

    private static final Logger LOG = LoggerFactory.getLogger(RegisterServlet.class);

    public RegisterServlet() {
        super();
    }

    public RegisterServlet(AuthService authService) {
        super(authService);
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        ensureCsrfToken(req);
        forwardJsp(req, resp, "register.jsp");
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String username = req.getParameter("username");
        String email = req.getParameter("email");
        String password = req.getParameter("password");
        String confirmPassword = req.getParameter("confirmPassword");

        try {
            AuthService authService = resolveAuthService(req);
            authService.register(username, email, password, confirmPassword, req.getRemoteAddr());
            SessionSecurity.setFlashSuccess(req, "Account created successfully. Please sign in.");
            redirect(req, resp, "/login");
        } catch (AuthValidationException ex) {
            renderError(req, resp, HttpServletResponse.SC_BAD_REQUEST, username, email, ex.getMessage());
        } catch (DuplicateAccountException ex) {
            renderError(req, resp, HttpServletResponse.SC_CONFLICT, username, email, ex.getMessage());
        } catch (SQLException ex) {
            LOG.error("Database failure during registration: {}", ex.getMessage());
            renderError(req, resp, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    username, email, "Unable to create account right now. Please try again.");
        }
    }

    private void renderError(
            HttpServletRequest req,
            HttpServletResponse resp,
            int status,
            String username,
            String email,
            String message) throws ServletException, IOException {
        resp.setStatus(status);
        req.setAttribute("usernameValue", username != null ? username.trim() : "");
        req.setAttribute("emailValue", email != null ? email.trim() : "");
        req.setAttribute("errorMessage", message);
        ensureCsrfToken(req);
        forwardJsp(req, resp, "register.jsp");
    }
}

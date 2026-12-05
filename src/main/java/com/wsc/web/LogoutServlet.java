package com.wsc.web;

import com.wsc.auth.AuthService;
import com.wsc.auth.AuthenticatedUser;
import com.wsc.security.SessionSecurity;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * Ends authenticated user sessions exclusively via POST /logout.
 */
@WebServlet("/logout")
public class LogoutServlet extends BaseWebServlet {

    public LogoutServlet() {
        super();
    }

    public LogoutServlet(AuthService authService) {
        super(authService);
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        resp.sendError(HttpServletResponse.SC_METHOD_NOT_ALLOWED, "Logout requires POST.");
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        AuthenticatedUser user = SessionSecurity.getAuthenticatedUser(req);
        if (user != null) {
            resolveAuthService(req).recordLogout(user, req.getRemoteAddr());
        }
        SessionSecurity.invalidateSession(req);
        redirect(req, resp, "/login?loggedOut=1");
    }
}

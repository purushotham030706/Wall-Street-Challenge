package com.wsc.web;

import com.wsc.auth.AuthenticatedUser;
import com.wsc.security.SessionSecurity;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * Minimal authenticated landing endpoint used to verify protected /app/* routing and logout flow.
 */
@WebServlet("/app/home")
public class AppHomeServlet extends BaseWebServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        AuthenticatedUser user = SessionSecurity.getAuthenticatedUser(req);
        if (user == null) {
            redirect(req, resp, "/login");
            return;
        }
        ensureCsrfToken(req);
        req.setAttribute("authUser", user);
        forwardJsp(req, resp, "app-home.jsp");
    }
}

package com.wsc.web;

import com.wsc.auth.AuthenticatedUser;
import com.wsc.career.CareerService;
import com.wsc.security.SessionSecurity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.sql.SQLException;
import java.util.Optional;

/**
 * Protected trader dashboard at /app/home: shows career creation CTA or active career summary.
 */
@WebServlet("/app/home")
public class AppHomeServlet extends BaseWebServlet {

    private static final Logger LOG = LoggerFactory.getLogger(AppHomeServlet.class);

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        AuthenticatedUser user = SessionSecurity.getAuthenticatedUser(req);
        if (user == null) {
            redirect(req, resp, "/login");
            return;
        }
        ensureCsrfToken(req);
        req.setAttribute("authUser", user);

        String flashSuccess = SessionSecurity.consumeFlashSuccess(req);
        if (flashSuccess != null) {
            req.setAttribute("successMessage", flashSuccess);
        }
        String flashError = SessionSecurity.consumeFlashError(req);
        if (flashError != null) {
            req.setAttribute("errorMessage", flashError);
        }

        try {
            CareerService careerService = AppServices.from(req.getServletContext()).careerService();
            Optional<CareerService.CareerSummary> career = careerService.findCareerForUser(user.userId());
            req.setAttribute("career", career.orElse(null));
        } catch (SQLException ex) {
            LOG.error("Failed to load career summary for user_id={}: {}", user.userId(), ex.getMessage());
            req.setAttribute("errorMessage", "Unable to load career summary.");
        }

        forwardJsp(req, resp, "app-home.jsp");
    }
}

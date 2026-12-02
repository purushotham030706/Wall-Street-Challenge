package com.wsc.web;

import com.wsc.auth.AuthenticatedUser;
import com.wsc.career.CareerService;
import com.wsc.security.SessionSecurity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.sql.SQLException;

/**
 * Creates a user's trading career with INR 10,00,000 starting capital via POST /app/career.
 */
@WebServlet("/app/career")
public class CareerServlet extends BaseWebServlet {

    private static final Logger LOG = LoggerFactory.getLogger(CareerServlet.class);

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        AuthenticatedUser user = SessionSecurity.getAuthenticatedUser(req);
        if (user == null) {
            redirect(req, resp, "/login");
            return;
        }

        try {
            CareerService careerService = AppServices.from(req.getServletContext()).careerService();
            CareerService.CareerSummary created = careerService.createCareerForUser(user.userId());
            SessionSecurity.setFlashSuccess(
                    req,
                    "Trading career activated with ₹10,00,000.00 starting capital (Sim Date: " + created.simDate() + ").");
        } catch (SQLException ex) {
            LOG.error("Failed to create career for user_id={}: {}", user.userId(), ex.getMessage());
            SessionSecurity.setFlashError(req, "Could not create career right now. Please try again.");
        }
        redirect(req, resp, "/app/home");
    }
}

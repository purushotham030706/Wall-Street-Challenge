package com.wsc.web;

import com.wsc.auth.AuthenticatedUser;
import com.wsc.security.SessionSecurity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.sql.SQLException;
import java.time.LocalDate;

/**
 * Advances the active career's simulated trading date by one weekday via POST /app/advance-day.
 */
@WebServlet("/app/advance-day")
public class AdvanceDayServlet extends BaseWebServlet {

    private static final Logger LOG = LoggerFactory.getLogger(AdvanceDayServlet.class);

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        AuthenticatedUser user = SessionSecurity.getAuthenticatedUser(req);
        if (user == null) {
            redirect(req, resp, "/login");
            return;
        }

        String returnTo = "/app/portfolio".equals(req.getParameter("returnTo")) ? "/app/portfolio" : "/app/market";
        try {
            LocalDate newDate = AppServices.from(req.getServletContext())
                    .demoMarketService()
                    .advanceCareerDay(user.userId());
            SessionSecurity.setFlashSuccess(req, "Simulated market advanced to " + newDate + " (SIMULATED MARKET DATA).");
        } catch (IllegalStateException ex) {
            SessionSecurity.setFlashError(req, "Create your trading career first.");
            redirect(req, resp, "/app/home");
            return;
        } catch (SQLException ex) {
            LOG.error("Advance day failed for user_id={}: {}", user.userId(), ex.getMessage());
            SessionSecurity.setFlashError(req, "Unable to advance simulated trading day.");
        }
        redirect(req, resp, returnTo);
    }
}

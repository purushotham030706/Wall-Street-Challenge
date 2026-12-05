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
 * Competitive seasons, AI trading rivals, and live decision log at /app/seasons.
 */
@WebServlet("/app/seasons")
public class SeasonsServlet extends BaseWebServlet {

    private static final Logger LOG = LoggerFactory.getLogger(SeasonsServlet.class);

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        AuthenticatedUser user = SessionSecurity.getAuthenticatedUser(req);
        if (user == null) {
            redirect(req, resp, "/login");
            return;
        }

        AppServices services = AppServices.from(req.getServletContext());
        try {
            Optional<CareerService.CareerSummary> maybeCareer = services.careerService().findCareerForUser(user.userId());
            if (maybeCareer.isEmpty()) {
                SessionSecurity.setFlashError(req, "Create your trading career first to join competitive seasons.");
                redirect(req, resp, "/app/home");
                return;
            }

            ensureCsrfToken(req);
            req.setAttribute("authUser", user);
            req.setAttribute("career", maybeCareer.get());
            req.setAttribute("activeSeason", services.seasonLeaderboardService().findActiveSeason().orElse(null));
            req.setAttribute("leaderboard", services.seasonLeaderboardService().listPublicLeaderboard(25));
            req.setAttribute("aiCompetitors", services.aiCompetitorService().listCompetitorsForUser(user.userId()));
            req.setAttribute("aiDecisions", services.aiCompetitorService().listRecentDecisionsForUser(user.userId(), 20));
            req.setAttribute("successMessage", SessionSecurity.consumeFlashSuccess(req));
            req.setAttribute("errorMessage", SessionSecurity.consumeFlashError(req));

            forwardJsp(req, resp, "seasons.jsp");
        } catch (SQLException ex) {
            LOG.error("Seasons load error for user_id={}: {}", user.userId(), ex.getMessage());
            resp.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Unable to load seasons & AI competitors.");
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        AuthenticatedUser user = SessionSecurity.getAuthenticatedUser(req);
        if (user == null) {
            redirect(req, resp, "/login");
            return;
        }

        AppServices services = AppServices.from(req.getServletContext());
        try {
            boolean joined = services.seasonLeaderboardService().joinActiveSeason(user.userId());
            if (joined) {
                SessionSecurity.setFlashSuccess(req, "Enrolled in active competitive season.");
            } else {
                SessionSecurity.setFlashSuccess(req, "Already enrolled in active season (or no active season available).");
            }
        } catch (SQLException ex) {
            LOG.error("Season join error for user_id={}: {}", user.userId(), ex.getMessage());
            SessionSecurity.setFlashError(req, "Unable to enroll in active season.");
        }
        redirect(req, resp, "/app/seasons");
    }
}

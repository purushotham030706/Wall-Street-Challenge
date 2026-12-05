package com.wsc.web;

import com.wsc.auth.AuthenticatedUser;
import com.wsc.career.CareerService;
import com.wsc.portfolio.PortfolioService;
import com.wsc.security.SessionSecurity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/**
 * Displays career achievements from achievement and career_achievement at /app/achievements.
 */
@WebServlet("/app/achievements")
public class AchievementsServlet extends BaseWebServlet {

    private static final Logger LOG = LoggerFactory.getLogger(AchievementsServlet.class);

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        AuthenticatedUser user = SessionSecurity.getAuthenticatedUser(req);
        if (user == null) {
            redirect(req, resp, "/login");
            return;
        }
        AppServices services = AppServices.from(req.getServletContext());
        try {
            Optional<CareerService.CareerSummary> career = services.careerService().findCareerForUser(user.userId());
            if (career.isEmpty()) {
                SessionSecurity.setFlashError(req, "Create your trading career first.");
                redirect(req, resp, "/app/home");
                return;
            }
            List<PortfolioService.AchievementView> achievements =
                    services.portfolioService().listAchievements(career.get().careerId());
            ensureCsrfToken(req);
            req.setAttribute("authUser", user);
            req.setAttribute("career", career.get());
            req.setAttribute("achievements", achievements);
            forwardJsp(req, resp, "achievements.jsp");
        } catch (SQLException ex) {
            LOG.error("Achievements load failed for user_id={}: {}", user.userId(), ex.getMessage());
            SessionSecurity.setFlashError(req, "Unable to load achievements.");
            redirect(req, resp, "/app/home");
        }
    }
}

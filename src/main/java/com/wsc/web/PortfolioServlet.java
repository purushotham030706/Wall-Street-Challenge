package com.wsc.web;

import com.wsc.auth.AuthenticatedUser;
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
import java.util.Optional;

/**
 * Renders the user's career portfolio valuation, holdings, and trade/ledger summary at /app/portfolio.
 */
@WebServlet("/app/portfolio")
public class PortfolioServlet extends BaseWebServlet {

    private static final Logger LOG = LoggerFactory.getLogger(PortfolioServlet.class);

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        AuthenticatedUser user = SessionSecurity.getAuthenticatedUser(req);
        if (user == null) {
            redirect(req, resp, "/login");
            return;
        }

        try {
            Optional<PortfolioService.PortfolioSummary> summary =
                    AppServices.from(req.getServletContext()).portfolioService().getPortfolioSummary(user.userId());
            if (summary.isEmpty()) {
                SessionSecurity.setFlashError(req, "Create your trading career first to view your portfolio.");
                redirect(req, resp, "/app/home");
                return;
            }

            ensureCsrfToken(req);
            req.setAttribute("authUser", user);
            req.setAttribute("portfolio", summary.get());
            req.setAttribute("successMessage", SessionSecurity.consumeFlashSuccess(req));
            req.setAttribute("errorMessage", SessionSecurity.consumeFlashError(req));
            forwardJsp(req, resp, "portfolio.jsp");
        } catch (SQLException ex) {
            LOG.error("Portfolio load error for user_id={}: {}", user.userId(), ex.getMessage());
            SessionSecurity.setFlashError(req, "Unable to load portfolio.");
            redirect(req, resp, "/app/home");
        }
    }
}

package com.wsc.web;

import com.wsc.auth.AuthenticatedUser;
import com.wsc.career.CareerService;
import com.wsc.market.DemoMarketService;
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
 * Serves the Bloomberg-style market watchlist and trade execution terminal at /app/market.
 */
@WebServlet("/app/market")
public class MarketServlet extends BaseWebServlet {

    private static final Logger LOG = LoggerFactory.getLogger(MarketServlet.class);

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
                SessionSecurity.setFlashError(req, "Create your trading career first to access the Market Terminal.");
                redirect(req, resp, "/app/home");
                return;
            }

            String q = req.getParameter("q");
            String type = req.getParameter("type");
            List<DemoMarketService.MarketQuote> quotes =
                    services.demoMarketService().listMarketQuotes(user.userId(), q, type);

            ensureCsrfToken(req);
            req.setAttribute("authUser", user);
            req.setAttribute("career", maybeCareer.get());
            req.setAttribute("quotes", quotes);
            req.setAttribute("searchQuery", q != null ? q.trim() : "");
            req.setAttribute("typeFilter", type != null ? type.trim().toUpperCase() : "ALL");
            req.setAttribute("successMessage", SessionSecurity.consumeFlashSuccess(req));
            req.setAttribute("errorMessage", SessionSecurity.consumeFlashError(req));

            forwardJsp(req, resp, "market.jsp");
        } catch (SQLException ex) {
            LOG.error("Market load error for user_id={}: {}", user.userId(), ex.getMessage());
            SessionSecurity.setFlashError(req, "Unable to load market data.");
            redirect(req, resp, "/app/home");
        }
    }
}

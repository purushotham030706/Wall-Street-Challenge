package com.wsc.web;

import com.wsc.auth.AuthenticatedUser;
import com.wsc.fx.FxService;
import com.wsc.market.DemoMarketService;
import com.wsc.market.MarketSessionService;
import com.wsc.season.SeasonLeaderboardService;
import com.wsc.security.SessionSecurity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Public institutional landing page at /home (forwarded from /).
 * Displays real DB-backed Indian & Global market previews, exchange statuses, and live leaderboard.
 */
@WebServlet("/home")
public class LandingServlet extends BaseWebServlet {

    private static final Logger LOG = LoggerFactory.getLogger(LandingServlet.class);

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        AuthenticatedUser authUser = SessionSecurity.getAuthenticatedUser(req);
        AppServices services = AppServices.from(req.getServletContext());

        try {
            List<DemoMarketService.MarketQuote> indiaQuotes =
                    services.demoMarketService().listPublicMarketPreview(MarketSessionService.MarketScope.INDIA);
            List<DemoMarketService.MarketQuote> globalQuotes =
                    services.demoMarketService().listPublicMarketPreview(MarketSessionService.MarketScope.GLOBAL);

            List<DemoMarketService.MarketQuote> indiaIndices = indiaQuotes.stream()
                    .filter(q -> "INDEX".equalsIgnoreCase(q.instrumentType()))
                    .limit(5)
                    .toList();
            List<DemoMarketService.MarketQuote> globalIndices = globalQuotes.stream()
                    .filter(q -> "INDEX".equalsIgnoreCase(q.instrumentType()))
                    .limit(6)
                    .toList();

            long previewChartId = !indiaIndices.isEmpty()
                    ? indiaIndices.get(0).instrumentId()
                    : (!indiaQuotes.isEmpty() ? indiaQuotes.get(0).instrumentId() : 1L);

            Map<String, FxService.FxQuote> fxRates = services.fxService().getRatesToBase("INR", LocalDate.now());
            List<SeasonLeaderboardService.LeaderboardEntry> leaderboard =
                    services.seasonLeaderboardService().listPublicLeaderboard(6);

            req.setAttribute("authUser", authUser);
            req.setAttribute("indiaIndices", indiaIndices);
            req.setAttribute("globalIndices", globalIndices);
            req.setAttribute("indiaCount", indiaQuotes.size());
            req.setAttribute("globalCount", globalQuotes.size());
            req.setAttribute("previewChartId", previewChartId);
            req.setAttribute("fxRates", fxRates);
            req.setAttribute("leaderboard", leaderboard);
            req.setAttribute("nseStatus", MarketSessionService.getExchangeStatus("NSE"));
            req.setAttribute("nasdaqStatus", MarketSessionService.getExchangeStatus("NASDAQ"));
            req.setAttribute("lseStatus", MarketSessionService.getExchangeStatus("LSE"));
            req.setAttribute("tseStatus", MarketSessionService.getExchangeStatus("TSE"));

            forwardJsp(req, resp, "landing.jsp");
        } catch (SQLException ex) {
            LOG.error("Landing page load error: {}", ex.getMessage());
            resp.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Unable to load market preview.");
        }
    }
}

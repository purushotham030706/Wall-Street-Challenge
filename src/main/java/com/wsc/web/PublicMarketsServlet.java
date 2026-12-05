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
 * Public market explorers and leaderboard routes:
 * /markets/india, /markets/global, /leaderboard
 */
@WebServlet(urlPatterns = {"/markets/india", "/markets/global", "/leaderboard"})
public class PublicMarketsServlet extends BaseWebServlet {

    private static final Logger LOG = LoggerFactory.getLogger(PublicMarketsServlet.class);

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        AuthenticatedUser authUser = SessionSecurity.getAuthenticatedUser(req);
        AppServices services = AppServices.from(req.getServletContext());
        String path = req.getServletPath();

        try {
            req.setAttribute("authUser", authUser);

            if ("/leaderboard".equals(path)) {
                req.setAttribute("activeSeason", services.seasonLeaderboardService().findActiveSeason().orElse(null));
                req.setAttribute("leaderboard", services.seasonLeaderboardService().listPublicLeaderboard(50));
                forwardJsp(req, resp, "public-leaderboard.jsp");
                return;
            }

            MarketSessionService.MarketScope scope = "/markets/global".equals(path)
                    ? MarketSessionService.MarketScope.GLOBAL
                    : MarketSessionService.MarketScope.INDIA;

            List<DemoMarketService.MarketQuote> quotes = services.demoMarketService().listPublicMarketPreview(scope);
            List<DemoMarketService.MarketQuote> indices = quotes.stream()
                    .filter(q -> "INDEX".equalsIgnoreCase(q.instrumentType()))
                    .toList();
            DemoMarketService.MarketMovers movers = DemoMarketService.computeMarketMovers(quotes, 5);

            long previewId = !indices.isEmpty()
                    ? indices.get(0).instrumentId()
                    : (!quotes.isEmpty() ? quotes.get(0).instrumentId() : 1L);

            List<MarketSessionService.ExchangeStatus> exchanges = scope == MarketSessionService.MarketScope.GLOBAL
                    ? List.of(
                    MarketSessionService.getExchangeStatus("NASDAQ"),
                    MarketSessionService.getExchangeStatus("NYSE"),
                    MarketSessionService.getExchangeStatus("LSE"),
                    MarketSessionService.getExchangeStatus("TSE"),
                    MarketSessionService.getExchangeStatus("HKEX"))
                    : List.of(
                    MarketSessionService.getExchangeStatus("NSE"),
                    MarketSessionService.getExchangeStatus("BSE"));

            Map<String, FxService.FxQuote> fxRates = services.fxService().getRatesToBase("INR", LocalDate.now());

            req.setAttribute("marketScope", scope.name());
            req.setAttribute("quotes", quotes);
            req.setAttribute("indices", indices);
            req.setAttribute("movers", movers);
            req.setAttribute("exchanges", exchanges);
            req.setAttribute("fxRates", fxRates);
            req.setAttribute("previewChartId", previewId);

            forwardJsp(req, resp, "public-market.jsp");
        } catch (SQLException ex) {
            LOG.error("Public route {} error: {}", path, ex.getMessage());
            resp.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Unable to load public market view.");
        }
    }
}

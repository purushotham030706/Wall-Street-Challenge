package com.wsc.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.wsc.auth.AuthenticatedUser;
import com.wsc.market.DemoMarketService;
import com.wsc.security.SessionSecurity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Advances the active career's simulated trading date by one session and returns updated quotes,
 * movers, and chart data as JSON for Live Sim auto-tick mode.
 */
@WebServlet("/app/api/sim-tick")
public class SimTickServlet extends BaseWebServlet {

    private static final Logger LOG = LoggerFactory.getLogger(SimTickServlet.class);
    private static final ObjectMapper MAPPER = new ObjectMapper()
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    private final DemoMarketService injectedMarketService;

    public SimTickServlet() {
        this.injectedMarketService = null;
    }

    public SimTickServlet(DemoMarketService marketService) {
        this.injectedMarketService = marketService;
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        resp.setContentType("application/json");
        resp.setCharacterEncoding("UTF-8");

        AuthenticatedUser user = SessionSecurity.getAuthenticatedUser(req);
        if (user == null) {
            writeError(resp, HttpServletResponse.SC_UNAUTHORIZED, "Authentication required.");
            return;
        }

        DemoMarketService marketService = injectedMarketService != null
                ? injectedMarketService
                : AppServices.from(req.getServletContext()).demoMarketService();

        long instrumentId = parsePositiveLong(req.getParameter("instrumentId"));
        String timeframe = req.getParameter("timeframe");
        com.wsc.market.MarketSessionService.MarketScope scope =
                com.wsc.market.MarketSessionService.MarketScope.parse(req.getParameter("scope"));
        if (scope == com.wsc.market.MarketSessionService.MarketScope.ALL) {
            scope = com.wsc.market.MarketSessionService.MarketScope.INDIA;
        }

        try {
            LocalDate newDate = marketService.advanceCareerDay(user.userId());
            List<DemoMarketService.MarketQuote> quotes =
                    marketService.listMarketQuotes(user.userId(), scope, null, "ALL", "ALL", "ALL", "symbol", "asc");
            DemoMarketService.MarketMovers movers = DemoMarketService.computeMarketMovers(quotes, 5);
            DemoMarketService.ChartDataResponse chart = instrumentId > 0
                    ? marketService.getChartData(user.userId(), instrumentId, timeframe)
                    : null;

            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("simulated", true);
            payload.put("simDate", newDate.toString());
            payload.put("quotes", quotes);
            payload.put("movers", movers);
            payload.put("chart", chart);

            resp.setStatus(HttpServletResponse.SC_OK);
            MAPPER.writeValue(resp.getWriter(), payload);
        } catch (IllegalStateException ex) {
            writeError(resp, HttpServletResponse.SC_CONFLICT, ex.getMessage());
        } catch (SQLException ex) {
            LOG.error("Sim tick error for user_id={}: {}", user.userId(), ex.getMessage());
            writeError(resp, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Unable to advance simulated market.");
        }
    }

    private static long parsePositiveLong(String raw) {
        if (raw == null || raw.isBlank()) {
            return -1L;
        }
        try {
            long val = Long.parseLong(raw.trim());
            return val > 0 ? val : -1L;
        } catch (NumberFormatException ex) {
            return -1L;
        }
    }

    private static void writeError(HttpServletResponse resp, int status, String message) throws IOException {
        resp.setStatus(status);
        MAPPER.writeValue(resp.getWriter(), Map.of("error", message));
    }
}

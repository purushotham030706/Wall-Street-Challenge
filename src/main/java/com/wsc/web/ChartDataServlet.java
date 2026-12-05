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
import java.util.Map;

/**
 * JSON API endpoint serving OHLCV candles and server-computed technical indicators (SMA 20/50, EMA 20)
 * from price_path_bar for TradingView Lightweight Charts.
 */
@WebServlet("/app/api/chart-data")
public class ChartDataServlet extends BaseWebServlet {

    private static final Logger LOG = LoggerFactory.getLogger(ChartDataServlet.class);
    private static final ObjectMapper MAPPER = new ObjectMapper()
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    private final DemoMarketService injectedMarketService;

    public ChartDataServlet() {
        this.injectedMarketService = null;
    }

    public ChartDataServlet(DemoMarketService marketService) {
        this.injectedMarketService = marketService;
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        resp.setContentType("application/json");
        resp.setCharacterEncoding("UTF-8");

        AuthenticatedUser user = SessionSecurity.getAuthenticatedUser(req);
        if (user == null) {
            writeError(resp, HttpServletResponse.SC_UNAUTHORIZED, "Authentication required.");
            return;
        }

        long instrumentId = parseInstrumentId(req.getParameter("instrumentId"));
        if (instrumentId <= 0) {
            writeError(resp, HttpServletResponse.SC_BAD_REQUEST, "Valid positive instrumentId is required.");
            return;
        }

        String timeframe = req.getParameter("timeframe");
        DemoMarketService marketService = injectedMarketService != null
                ? injectedMarketService
                : AppServices.from(req.getServletContext()).demoMarketService();

        try {
            DemoMarketService.ChartDataResponse chartData =
                    marketService.getChartData(user.userId(), instrumentId, timeframe);
            if (chartData == null) {
                writeError(resp, HttpServletResponse.SC_NOT_FOUND, "Instrument not found or inactive.");
                return;
            }
            resp.setStatus(HttpServletResponse.SC_OK);
            MAPPER.writeValue(resp.getWriter(), chartData);
        } catch (IllegalStateException ex) {
            writeError(resp, HttpServletResponse.SC_CONFLICT, ex.getMessage());
        } catch (SQLException ex) {
            LOG.error("Chart data query error for user_id={}, instrument_id={}: {}",
                    user.userId(), instrumentId, ex.getMessage());
            writeError(resp, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Unable to load chart data.");
        }
    }

    private static long parseInstrumentId(String raw) {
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

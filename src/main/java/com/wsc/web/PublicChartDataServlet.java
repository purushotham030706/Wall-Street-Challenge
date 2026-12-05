package com.wsc.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.wsc.market.DemoMarketService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.sql.SQLException;
import java.util.Map;

/**
 * Public read-only chart JSON endpoint for the Landing Page and public market explorers.
 */
@WebServlet("/api/public-chart-data")
public class PublicChartDataServlet extends BaseWebServlet {

    private static final Logger LOG = LoggerFactory.getLogger(PublicChartDataServlet.class);
    private static final ObjectMapper MAPPER = new ObjectMapper()
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        resp.setContentType("application/json");
        resp.setCharacterEncoding("UTF-8");

        long instrumentId = parsePositiveLong(req.getParameter("instrumentId"));
        if (instrumentId <= 0) {
            resp.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            MAPPER.writeValue(resp.getWriter(), Map.of("error", "Valid positive instrumentId is required."));
            return;
        }

        String timeframe = req.getParameter("timeframe");
        try {
            DemoMarketService.ChartDataResponse data = AppServices.from(req.getServletContext())
                    .demoMarketService()
                    .getPublicChartData(instrumentId, timeframe);
            if (data == null) {
                resp.setStatus(HttpServletResponse.SC_NOT_FOUND);
                MAPPER.writeValue(resp.getWriter(), Map.of("error", "Instrument not found."));
                return;
            }
            resp.setStatus(HttpServletResponse.SC_OK);
            MAPPER.writeValue(resp.getWriter(), data);
        } catch (SQLException ex) {
            LOG.error("Public chart error for instrument_id={}: {}", instrumentId, ex.getMessage());
            resp.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            MAPPER.writeValue(resp.getWriter(), Map.of("error", "Unable to load chart data."));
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
}

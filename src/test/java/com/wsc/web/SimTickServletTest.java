package com.wsc.web;

import com.wsc.auth.AuthenticatedUser;
import com.wsc.common.tx.TransactionManager;
import com.wsc.market.DemoMarketService;
import com.wsc.security.SessionSecurity;
import org.junit.jupiter.api.Test;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import javax.sql.DataSource;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SimTickServletTest {

    @Test
    void returns401WhenUnauthenticated() throws Exception {
        SimTickServlet servlet = new SimTickServlet(stubService());
        Exchange ex = new Exchange(null, Map.of());
        servlet.doPost(ex.request(), ex.response());
        assertEquals(HttpServletResponse.SC_UNAUTHORIZED, ex.status);
        assertTrue(ex.body().contains("Authentication required"));
    }

    @Test
    void returns200WithSimDateQuotesMoversAndChart() throws Exception {
        AuthenticatedUser user = new AuthenticatedUser(1L, "trader1", "USER");
        SimTickServlet servlet = new SimTickServlet(stubService());
        Exchange ex = new Exchange(user, Map.of("instrumentId", "1", "timeframe", "1M"));
        servlet.doPost(ex.request(), ex.response());

        assertEquals(HttpServletResponse.SC_OK, ex.status);
        String json = ex.body();
        assertTrue(json.contains("\"simulated\":true"));
        assertTrue(json.contains("\"simDate\":\"2026-12-02\""));
        assertTrue(json.contains("\"symbol\":\"RELIANCE\""));
        assertTrue(json.contains("\"movers\""));
        assertTrue(json.contains("\"chart\""));
    }

    private static DemoMarketService stubService() {
        DataSource dummyDs = (DataSource) Proxy.newProxyInstance(
                DataSource.class.getClassLoader(),
                new Class<?>[]{DataSource.class},
                (p, m, args) -> null);
        return new DemoMarketService(new TransactionManager(dummyDs)) {
            @Override
            public LocalDate advanceCareerDay(long userId) {
                return LocalDate.of(2026, 12, 2);
            }

            @Override
            public List<MarketQuote> listMarketQuotes(
                    long userId,
                    com.wsc.market.MarketSessionService.MarketScope scope,
                    String search, String exch, String type, String sector, String sortBy, String sortDir) {
                return List.of(new MarketQuote(
                        1L, "RELIANCE", "Reliance Industries Ltd", "EQUITY", "NSE", "Energy", true,
                        new BigDecimal("2950.00"), new BigDecimal("2900.00"), new BigDecimal("50.00"),
                        new BigDecimal("1.72"), 200000L, BigDecimal.ZERO));
            }

            @Override
            public ChartDataResponse getChartData(long userId, long instrumentId, String timeframe) {
                ChartInstrumentInfo info = new ChartInstrumentInfo(
                        1L, "RELIANCE", "Reliance Industries Ltd", "NSE", "Energy", "EQUITY", true);
                List<RawBar> bars = List.of(new RawBar(
                        LocalDate.of(2026, 12, 2),
                        new BigDecimal("2900.00"), new BigDecimal("2960.00"),
                        new BigDecimal("2895.00"), new BigDecimal("2950.00"), 200000L));
                return buildChartResponse(info, timeframe, bars);
            }
        };
    }

    private static final class Exchange {
        final Map<String, String> params;
        final Map<String, Object> sessionAttrs = new HashMap<>();
        final StringWriter writer = new StringWriter();
        final PrintWriter printWriter = new PrintWriter(writer);
        int status = 200;

        Exchange(AuthenticatedUser user, Map<String, String> params) {
            this.params = params;
            if (user != null) {
                sessionAttrs.put(SessionSecurity.AUTH_USER_ATTR, user);
            }
        }

        HttpServletRequest request() {
            HttpSession session = (HttpSession) Proxy.newProxyInstance(
                    HttpSession.class.getClassLoader(),
                    new Class<?>[]{HttpSession.class},
                    (p, m, args) -> switch (m.getName()) {
                        case "getAttribute" -> sessionAttrs.get(args[0]);
                        default -> null;
                    });
            return (HttpServletRequest) Proxy.newProxyInstance(
                    HttpServletRequest.class.getClassLoader(),
                    new Class<?>[]{HttpServletRequest.class},
                    (p, m, args) -> switch (m.getName()) {
                        case "getParameter" -> params.get(args[0]);
                        case "getSession" -> {
                            boolean create = args == null || args.length == 0 || Boolean.TRUE.equals(args[0]);
                            yield (!sessionAttrs.isEmpty() || create) ? session : null;
                        }
                        default -> null;
                    });
        }

        HttpServletResponse response() {
            return (HttpServletResponse) Proxy.newProxyInstance(
                    HttpServletResponse.class.getClassLoader(),
                    new Class<?>[]{HttpServletResponse.class},
                    (p, m, args) -> switch (m.getName()) {
                        case "setStatus" -> {
                            status = (Integer) args[0];
                            yield null;
                        }
                        case "getWriter" -> printWriter;
                        default -> null;
                    });
        }

        String body() {
            printWriter.flush();
            return writer.toString();
        }
    }
}

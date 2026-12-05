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

class ChartDataServletTest {

    @Test
    void returns401WhenUnauthenticated() throws Exception {
        ChartDataServlet servlet = new ChartDataServlet(stubMarketService(null));
        Exchange ex = new Exchange(null, Map.of("instrumentId", "1"));
        servlet.doGet(ex.request(), ex.response());
        assertEquals(HttpServletResponse.SC_UNAUTHORIZED, ex.status);
        assertTrue(ex.body().contains("Authentication required"));
    }

    @Test
    void returns400WhenInstrumentIdInvalid() throws Exception {
        AuthenticatedUser user = new AuthenticatedUser(1L, "trader1", "USER");
        ChartDataServlet servlet = new ChartDataServlet(stubMarketService(null));
        Exchange ex = new Exchange(user, Map.of("instrumentId", "abc"));
        servlet.doGet(ex.request(), ex.response());
        assertEquals(HttpServletResponse.SC_BAD_REQUEST, ex.status);
        assertTrue(ex.body().contains("Valid positive instrumentId"));
    }

    @Test
    void returns404WhenInstrumentNotFound() throws Exception {
        AuthenticatedUser user = new AuthenticatedUser(1L, "trader1", "USER");
        ChartDataServlet servlet = new ChartDataServlet(stubMarketService(null));
        Exchange ex = new Exchange(user, Map.of("instrumentId", "999"));
        servlet.doGet(ex.request(), ex.response());
        assertEquals(HttpServletResponse.SC_NOT_FOUND, ex.status);
        assertTrue(ex.body().contains("Instrument not found"));
    }

    @Test
    void returns200JsonWithCandlesAndSimulatedLabel() throws Exception {
        AuthenticatedUser user = new AuthenticatedUser(1L, "trader1", "USER");
        DemoMarketService.ChartInstrumentInfo info = new DemoMarketService.ChartInstrumentInfo(
                1L, "RELIANCE", "Reliance Industries Ltd", "NSE", "Energy", "EQUITY", true);
        List<DemoMarketService.RawBar> bars = List.of(
                new DemoMarketService.RawBar(LocalDate.of(2026, 11, 30),
                        new BigDecimal("2900.00"), new BigDecimal("2930.00"),
                        new BigDecimal("2890.00"), new BigDecimal("2920.00"), 150000L),
                new DemoMarketService.RawBar(LocalDate.of(2026, 12, 1),
                        new BigDecimal("2920.00"), new BigDecimal("2960.00"),
                        new BigDecimal("2910.00"), new BigDecimal("2950.00"), 180000L)
        );
        DemoMarketService.ChartDataResponse payload = DemoMarketService.buildChartResponse(info, "1M", bars);
        ChartDataServlet servlet = new ChartDataServlet(stubMarketService(payload));

        Exchange ex = new Exchange(user, Map.of("instrumentId", "1", "timeframe", "1M"));
        servlet.doGet(ex.request(), ex.response());

        assertEquals(HttpServletResponse.SC_OK, ex.status);
        String json = ex.body();
        assertTrue(json.contains("\"simulated\":true"));
        assertTrue(json.contains("SIMULATED MARKET DATA"));
        assertTrue(json.contains("\"symbol\":\"RELIANCE\""));
        assertTrue(json.contains("\"barCount\":2"));
    }

    private static DemoMarketService stubMarketService(DemoMarketService.ChartDataResponse response) {
        DataSource dummyDs = (DataSource) Proxy.newProxyInstance(
                DataSource.class.getClassLoader(),
                new Class<?>[]{DataSource.class},
                (p, m, args) -> null);
        return new DemoMarketService(new TransactionManager(dummyDs)) {
            @Override
            public ChartDataResponse getChartData(long userId, long instrumentId, String timeframe) {
                return response;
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
                        case "setAttribute" -> {
                            sessionAttrs.put((String) args[0], args[1]);
                            yield null;
                        }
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

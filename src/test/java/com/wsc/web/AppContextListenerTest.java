package com.wsc.web;

import com.wsc.auth.AuthService;
import com.wsc.career.CareerOwnershipService;
import com.wsc.career.CareerService;
import com.wsc.common.tx.TransactionManager;
import com.wsc.config.DatabaseConfig;
import com.wsc.db.HikariDataSourceFactory;
import com.wsc.ingestion.HistoricalDataValidator;
import com.wsc.market.DemoMarketService;
import com.wsc.portfolio.PortfolioService;
import com.wsc.trading.TradeExecutionService;
import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.Test;

import javax.servlet.ServletContext;
import javax.servlet.ServletContextEvent;
import java.lang.reflect.Proxy;
import java.util.Collections;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AppContextListenerTest {

    @Test
    void registersServicesOnStartupAndClosesHikariPoolOnShutdown() {
        Map<String, String> env = Map.of(
                DatabaseConfig.ENV_DEV_URL, "jdbc:mysql://localhost:3306/wsc?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC",
                DatabaseConfig.ENV_DEV_USER, "wsc_app",
                DatabaseConfig.ENV_DEV_PASSWORD, "SecretDevPass#2026"
        );
        DatabaseConfig config = new DatabaseConfig(env::get);
        AtomicReference<HikariDataSource> createdPool = new AtomicReference<>();

        AppContextListener listener = new AppContextListener(config, settings -> {
            HikariDataSource ds = HikariDataSourceFactory.create(settings, false);
            createdPool.set(ds);
            return ds;
        });

        Map<String, Object> attrs = new ConcurrentHashMap<>();
        ServletContext context = mockServletContext(attrs);
        ServletContextEvent event = new ServletContextEvent(context);

        listener.contextInitialized(event);

        HikariDataSource pool = createdPool.get();
        assertNotNull(pool);
        assertFalse(pool.isClosed());

        AppServices services = AppServices.from(context);
        assertSame(pool, services.dataSource());
        assertSame(pool, context.getAttribute(AppServices.ATTR_DATA_SOURCE));
        assertSame(services.transactionManager(), context.getAttribute(AppServices.ATTR_TRANSACTION_MANAGER));
        assertSame(services.authService(), context.getAttribute(AppServices.ATTR_AUTH_SERVICE));
        assertSame(services.careerOwnershipService(), context.getAttribute(AppServices.ATTR_CAREER_SERVICE));
        assertSame(services.careerService(), context.getAttribute(AppServices.ATTR_CAREER_APP_SERVICE));
        assertSame(services.demoMarketService(), context.getAttribute(AppServices.ATTR_MARKET_SERVICE));
        assertSame(services.portfolioService(), context.getAttribute(AppServices.ATTR_PORTFOLIO_SERVICE));
        assertSame(services.tradeExecutionService(), context.getAttribute(AppServices.ATTR_TRADE_SERVICE));
        assertSame(services.historicalDataValidator(), context.getAttribute(AppServices.ATTR_HISTORICAL_VALIDATOR));
        assertEquals(TransactionManager.class, services.transactionManager().getClass());
        assertEquals(AuthService.class, services.authService().getClass());
        assertEquals(CareerOwnershipService.class, services.careerOwnershipService().getClass());
        assertEquals(CareerService.class, services.careerService().getClass());
        assertEquals(DemoMarketService.class, services.demoMarketService().getClass());
        assertEquals(PortfolioService.class, services.portfolioService().getClass());
        assertEquals(TradeExecutionService.class, services.tradeExecutionService().getClass());
        assertEquals(HistoricalDataValidator.class, services.historicalDataValidator().getClass());

        listener.contextDestroyed(event);

        assertTrue(pool.isClosed());
        assertTrue(attrs.isEmpty());
        assertNull(context.getAttribute(AppServices.ATTR_DATA_SOURCE));
        assertThrows(IllegalStateException.class, () -> AppServices.from(context));

        // Idempotent repeated shutdown call does not throw
        listener.contextDestroyed(event);
    }

    @Test
    void failsStartupCleanlyWhenDevelopmentEnvVarsAreMissing() {
        DatabaseConfig missingEnv = new DatabaseConfig(k -> null);
        AppContextListener listener = new AppContextListener(
                missingEnv,
                settings -> HikariDataSourceFactory.create(settings, false));

        Map<String, Object> attrs = new ConcurrentHashMap<>();
        ServletContext context = mockServletContext(attrs);
        ServletContextEvent event = new ServletContextEvent(context);

        assertThrows(IllegalStateException.class, () -> listener.contextInitialized(event));
        assertTrue(attrs.isEmpty());
        assertThrows(IllegalStateException.class, () -> AppServices.from(context));
    }

    private static ServletContext mockServletContext(Map<String, Object> attrs) {
        return (ServletContext) Proxy.newProxyInstance(
                AppContextListenerTest.class.getClassLoader(),
                new Class<?>[]{ServletContext.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getAttribute" -> attrs.get((String) args[0]);
                    case "setAttribute" -> {
                        attrs.put((String) args[0], args[1]);
                        yield null;
                    }
                    case "removeAttribute" -> {
                        attrs.remove((String) args[0]);
                        yield null;
                    }
                    case "getAttributeNames" -> Collections.enumeration(attrs.keySet());
                    default -> throw new UnsupportedOperationException("Unexpected ServletContext call: " + method.getName());
                });
    }
}

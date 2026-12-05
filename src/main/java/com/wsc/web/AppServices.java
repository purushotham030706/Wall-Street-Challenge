package com.wsc.web;

import com.wsc.ai.AiCompetitorService;
import com.wsc.auth.AuthService;
import com.wsc.career.CareerOwnershipService;
import com.wsc.career.CareerService;
import com.wsc.common.tx.TransactionManager;
import com.wsc.fx.FxService;
import com.wsc.ingestion.HistoricalDataValidator;
import com.wsc.market.DemoMarketService;
import com.wsc.portfolio.PortfolioService;
import com.wsc.season.SeasonLeaderboardService;
import com.wsc.trading.TradeExecutionService;

import javax.servlet.ServletContext;
import javax.sql.DataSource;
import java.util.List;
import java.util.Objects;

/**
 * Immutable holder of shared application services exposed to servlets via {@link ServletContext}.
 */
public record AppServices(
        DataSource dataSource,
        TransactionManager transactionManager,
        AuthService authService,
        CareerOwnershipService careerOwnershipService,
        DemoMarketService demoMarketService,
        CareerService careerService,
        PortfolioService portfolioService,
        TradeExecutionService tradeExecutionService,
        HistoricalDataValidator historicalDataValidator,
        FxService fxService,
        AiCompetitorService aiCompetitorService,
        SeasonLeaderboardService seasonLeaderboardService) {

    public static final String CONTEXT_KEY = AppServices.class.getName();
    public static final String ATTR_DATA_SOURCE = "wsc.dataSource";
    public static final String ATTR_TRANSACTION_MANAGER = "wsc.transactionManager";
    public static final String ATTR_AUTH_SERVICE = "wsc.authService";
    public static final String ATTR_CAREER_SERVICE = "wsc.careerOwnershipService";
    public static final String ATTR_CAREER_APP_SERVICE = "wsc.careerService";
    public static final String ATTR_MARKET_SERVICE = "wsc.demoMarketService";
    public static final String ATTR_PORTFOLIO_SERVICE = "wsc.portfolioService";
    public static final String ATTR_TRADE_SERVICE = "wsc.tradeExecutionService";
    public static final String ATTR_HISTORICAL_VALIDATOR = "wsc.historicalDataValidator";

    private static final List<String> ALL_ATTRIBUTES = List.of(
            CONTEXT_KEY,
            ATTR_DATA_SOURCE,
            ATTR_TRANSACTION_MANAGER,
            ATTR_AUTH_SERVICE,
            ATTR_CAREER_SERVICE,
            ATTR_CAREER_APP_SERVICE,
            ATTR_MARKET_SERVICE,
            ATTR_PORTFOLIO_SERVICE,
            ATTR_TRADE_SERVICE,
            ATTR_HISTORICAL_VALIDATOR
    );

    public AppServices {
        Objects.requireNonNull(dataSource, "dataSource");
        Objects.requireNonNull(transactionManager, "transactionManager");
        Objects.requireNonNull(authService, "authService");
        Objects.requireNonNull(careerOwnershipService, "careerOwnershipService");
        Objects.requireNonNull(demoMarketService, "demoMarketService");
        Objects.requireNonNull(careerService, "careerService");
        Objects.requireNonNull(portfolioService, "portfolioService");
        Objects.requireNonNull(tradeExecutionService, "tradeExecutionService");
        Objects.requireNonNull(historicalDataValidator, "historicalDataValidator");
    }

    /**
     * Retrieves the initialized {@link AppServices} container from the servlet context.
     */
    public static AppServices from(ServletContext context) {
        Objects.requireNonNull(context, "context");
        Object attr = context.getAttribute(CONTEXT_KEY);
        if (!(attr instanceof AppServices services)) {
            throw new IllegalStateException("Application services are not initialized in ServletContext");
        }
        return services;
    }

    static void register(ServletContext context, AppServices services) {
        Objects.requireNonNull(context, "context");
        Objects.requireNonNull(services, "services");
        context.setAttribute(CONTEXT_KEY, services);
        context.setAttribute(ATTR_DATA_SOURCE, services.dataSource());
        context.setAttribute(ATTR_TRANSACTION_MANAGER, services.transactionManager());
        context.setAttribute(ATTR_AUTH_SERVICE, services.authService());
        context.setAttribute(ATTR_CAREER_SERVICE, services.careerOwnershipService());
        context.setAttribute(ATTR_CAREER_APP_SERVICE, services.careerService());
        context.setAttribute(ATTR_MARKET_SERVICE, services.demoMarketService());
        context.setAttribute(ATTR_PORTFOLIO_SERVICE, services.portfolioService());
        context.setAttribute(ATTR_TRADE_SERVICE, services.tradeExecutionService());
        context.setAttribute(ATTR_HISTORICAL_VALIDATOR, services.historicalDataValidator());
    }

    static void unregister(ServletContext context) {
        if (context == null) {
            return;
        }
        for (String key : ALL_ATTRIBUTES) {
            context.removeAttribute(key);
        }
    }
}

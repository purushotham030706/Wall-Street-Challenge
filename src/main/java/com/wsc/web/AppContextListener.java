package com.wsc.web;

import com.wsc.ai.AiCompetitorService;
import com.wsc.auth.AuthService;
import com.wsc.career.CareerOwnershipService;
import com.wsc.career.CareerService;
import com.wsc.common.tx.TransactionManager;
import com.wsc.config.DatabaseConfig;
import com.wsc.db.HikariDataSourceFactory;
import com.wsc.fx.FxService;
import com.wsc.ingestion.HistoricalDataValidator;
import com.wsc.market.DemoMarketService;
import com.wsc.portfolio.PortfolioService;
import com.wsc.season.SeasonLeaderboardService;
import com.wsc.trading.TradeExecutionService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.servlet.ServletContext;
import javax.servlet.ServletContextEvent;
import javax.servlet.ServletContextListener;
import javax.servlet.annotation.WebListener;
import javax.sql.DataSource;
import java.util.Objects;
import java.util.function.Function;

/**
 * Bootstraps the environment-configured HikariCP pool and core WSC services on servlet startup,
 * and closes the connection pool deterministically on servlet shutdown.
 */
@WebListener
public class AppContextListener implements ServletContextListener {

    private static final Logger LOG = LoggerFactory.getLogger(AppContextListener.class);

    private final DatabaseConfig databaseConfig;
    private final Function<DatabaseConfig.DbSettings, DataSource> dataSourceFactory;
    private volatile DataSource managedDataSource;

    public AppContextListener() {
        this(new DatabaseConfig(), settings -> HikariDataSourceFactory.create(settings, true));
    }

    public AppContextListener(
            DatabaseConfig databaseConfig,
            Function<DatabaseConfig.DbSettings, DataSource> dataSourceFactory) {
        this.databaseConfig = Objects.requireNonNull(databaseConfig, "databaseConfig");
        this.dataSourceFactory = Objects.requireNonNull(dataSourceFactory, "dataSourceFactory");
    }

    @Override
    public void contextInitialized(ServletContextEvent sce) {
        Objects.requireNonNull(sce, "sce");
        ServletContext context = Objects.requireNonNull(sce.getServletContext(), "servletContext");

        DatabaseConfig.DbSettings settings = databaseConfig.loadDevelopment();
        LOG.info("Starting Wall Street Challenge context with {}", settings);

        DataSource dataSource = Objects.requireNonNull(
                dataSourceFactory.apply(settings),
                "dataSourceFactory returned null");
        this.managedDataSource = dataSource;

        try {
            TransactionManager txManager = new TransactionManager(dataSource);
            FxService fxService = new FxService(txManager);
            AuthService authService = new AuthService(txManager);
            CareerOwnershipService ownershipService = new CareerOwnershipService();
            DemoMarketService demoMarketService = new DemoMarketService(txManager);
            CareerService careerService = new CareerService(txManager, ownershipService, demoMarketService);
            PortfolioService portfolioService = new PortfolioService(txManager, careerService, fxService);
            TradeExecutionService tradeService = new TradeExecutionService(txManager, fxService);
            AiCompetitorService aiCompetitorService = new AiCompetitorService(txManager, tradeService, fxService);
            demoMarketService.setAiCompetitorService(aiCompetitorService);
            SeasonLeaderboardService seasonLeaderboardService = new SeasonLeaderboardService(txManager);
            HistoricalDataValidator validator = new HistoricalDataValidator();

            AppServices services = new AppServices(
                    dataSource,
                    txManager,
                    authService,
                    ownershipService,
                    demoMarketService,
                    careerService,
                    portfolioService,
                    tradeService,
                    validator,
                    fxService,
                    aiCompetitorService,
                    seasonLeaderboardService);
            AppServices.register(context, services);
            LOG.info("Wall Street Challenge services registered in ServletContext");
        } catch (RuntimeException | Error ex) {
            this.managedDataSource = null;
            AppServices.unregister(context);
            closeQuietly(dataSource);
            throw ex;
        }
    }

    @Override
    public void contextDestroyed(ServletContextEvent sce) {
        ServletContext context = sce != null ? sce.getServletContext() : null;
        DataSource dataSource = this.managedDataSource;
        if (dataSource == null && context != null) {
            Object attr = context.getAttribute(AppServices.ATTR_DATA_SOURCE);
            if (attr instanceof DataSource fallback) {
                dataSource = fallback;
            }
        }
        this.managedDataSource = null;
        AppServices.unregister(context);
        closeQuietly(dataSource);
        LOG.info("Wall Street Challenge context destroyed and connection pool closed");
    }

    private static void closeQuietly(DataSource dataSource) {
        if (dataSource instanceof AutoCloseable closeable) {
            try {
                closeable.close();
            } catch (Exception ex) {
                LOG.warn("Failed to close application DataSource cleanly: {}", ex.getMessage());
            }
        }
    }
}

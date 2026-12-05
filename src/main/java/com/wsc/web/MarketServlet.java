package com.wsc.web;

import com.wsc.auth.AuthenticatedUser;
import com.wsc.career.CareerService;
import com.wsc.fx.FxService;
import com.wsc.market.DemoMarketService;
import com.wsc.market.MarketSessionService;
import com.wsc.portfolio.PortfolioService;
import com.wsc.security.SessionSecurity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Institutional trading workstation at /app/market, /app/market/india, and /app/market/global.
 */
@WebServlet(urlPatterns = {"/app/market", "/app/market/india", "/app/market/global"})
public class MarketServlet extends BaseWebServlet {

    private static final Logger LOG = LoggerFactory.getLogger(MarketServlet.class);

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        AuthenticatedUser user = SessionSecurity.getAuthenticatedUser(req);
        if (user == null) {
            redirect(req, resp, "/login");
            return;
        }

        AppServices services = AppServices.from(req.getServletContext());
        try {
            Optional<CareerService.CareerSummary> maybeCareer = services.careerService().findCareerForUser(user.userId());
            if (maybeCareer.isEmpty()) {
                SessionSecurity.setFlashError(req, "Create your trading career first to access the Market Workstation.");
                redirect(req, resp, "/app/home");
                return;
            }

            String servletPath = req.getServletPath();
            String scopeParam = req.getParameter("scope");
            MarketSessionService.MarketScope scope;
            if ("/app/market/global".equals(servletPath) || "GLOBAL".equalsIgnoreCase(scopeParam)) {
                scope = MarketSessionService.MarketScope.GLOBAL;
            } else if ("/app/market/india".equals(servletPath) || "INDIA".equalsIgnoreCase(scopeParam)) {
                scope = MarketSessionService.MarketScope.INDIA;
            } else {
                Object pref = req.getSession(false) != null ? req.getSession(false).getAttribute("wsc.preferredMarket") : null;
                scope = "GLOBAL".equals(pref) ? MarketSessionService.MarketScope.GLOBAL : MarketSessionService.MarketScope.INDIA;
            }
            if (req.getSession(false) != null) {
                req.getSession(false).setAttribute("wsc.preferredMarket", scope.name());
            }

            String q = req.getParameter("q");
            String exchange = req.getParameter("exchange");
            String type = req.getParameter("type");
            String sector = req.getParameter("sector");
            String sort = req.getParameter("sort");
            String dir = req.getParameter("dir");
            String view = req.getParameter("view");

            List<DemoMarketService.MarketQuote> allQuotes = services.demoMarketService()
                    .listMarketQuotes(user.userId(), scope, null, "ALL", "ALL", "ALL", "symbol", "asc");
            List<DemoMarketService.MarketQuote> filteredQuotes = services.demoMarketService()
                    .listMarketQuotes(user.userId(), scope, q, exchange, type, sector, sort, dir);

            if ("watchlist".equalsIgnoreCase(view)) {
                filteredQuotes = filteredQuotes.stream()
                        .filter(it -> it.heldQuantity().signum() > 0 || !it.tradable()
                                || List.of("RELIANCE", "TCS", "HDFCBANK", "INFY", "ICICIBANK", "SBIN",
                                "AAPL", "MSFT", "NVDA", "GOOGL", "SHEL", "7203.T", "0700.HK").contains(it.symbol()))
                        .toList();
            }

            List<DemoMarketService.MarketQuote> indices = allQuotes.stream()
                    .filter(it -> "INDEX".equalsIgnoreCase(it.instrumentType()))
                    .toList();
            DemoMarketService.MarketMovers movers = DemoMarketService.computeMarketMovers(allQuotes, 5);
            List<String> sectors = services.demoMarketService().listActiveSectors();
            List<PortfolioService.RecentTradeView> recentTrades = services.portfolioService().listTrades(user.userId(), 8);
            Map<String, FxService.FxQuote> fxRates = services.fxService().getRatesToBase("INR", maybeCareer.get().simDate());

            List<MarketSessionService.ExchangeStatus> exchangeStatuses = scope == MarketSessionService.MarketScope.GLOBAL
                    ? List.of(
                    MarketSessionService.getExchangeStatus("NASDAQ"),
                    MarketSessionService.getExchangeStatus("NYSE"),
                    MarketSessionService.getExchangeStatus("LSE"),
                    MarketSessionService.getExchangeStatus("TSE"),
                    MarketSessionService.getExchangeStatus("HKEX"))
                    : List.of(
                    MarketSessionService.getExchangeStatus("NSE"),
                    MarketSessionService.getExchangeStatus("BSE"));

            long selectedId = resolveSelectedInstrumentId(req.getParameter("instrumentId"), filteredQuotes, allQuotes);

            ensureCsrfToken(req);
            req.setAttribute("authUser", user);
            req.setAttribute("career", maybeCareer.get());
            req.setAttribute("marketScope", scope.name());
            req.setAttribute("quotes", filteredQuotes);
            req.setAttribute("allTradableQuotes", allQuotes.stream().filter(DemoMarketService.MarketQuote::tradable).toList());
            req.setAttribute("indices", indices);
            req.setAttribute("movers", movers);
            req.setAttribute("sectors", sectors);
            req.setAttribute("recentTrades", recentTrades);
            req.setAttribute("fxRates", fxRates);
            req.setAttribute("exchangeStatuses", exchangeStatuses);
            req.setAttribute("selectedInstrumentId", selectedId);
            req.setAttribute("searchQuery", q != null ? q.trim() : "");
            req.setAttribute("exchangeFilter", exchange != null && !exchange.isBlank() ? exchange.trim().toUpperCase() : "ALL");
            req.setAttribute("typeFilter", type != null && !type.isBlank() ? type.trim().toUpperCase() : "ALL");
            req.setAttribute("sectorFilter", sector != null && !sector.isBlank() ? sector.trim() : "ALL");
            req.setAttribute("sortBy", sort != null && !sort.isBlank() ? sort.trim().toLowerCase() : "symbol");
            req.setAttribute("sortDir", "desc".equalsIgnoreCase(dir) ? "desc" : "asc");
            req.setAttribute("viewMode", "watchlist".equalsIgnoreCase(view) ? "watchlist" : "markets");
            req.setAttribute("successMessage", SessionSecurity.consumeFlashSuccess(req));
            req.setAttribute("errorMessage", SessionSecurity.consumeFlashError(req));

            forwardJsp(req, resp, "market.jsp");
        } catch (SQLException ex) {
            LOG.error("Market load error for user_id={}: {}", user.userId(), ex.getMessage());
            SessionSecurity.setFlashError(req, "Unable to load market workstation.");
            redirect(req, resp, "/app/home");
        }
    }

    private static long resolveSelectedInstrumentId(
            String rawId,
            List<DemoMarketService.MarketQuote> filtered,
            List<DemoMarketService.MarketQuote> all) {
        if (rawId != null && !rawId.isBlank()) {
            try {
                long parsed = Long.parseLong(rawId.trim());
                if (all.stream().anyMatch(q -> q.instrumentId() == parsed)) {
                    return parsed;
                }
            } catch (NumberFormatException ignored) {
            }
        }
        return filtered.stream()
                .filter(DemoMarketService.MarketQuote::tradable)
                .map(DemoMarketService.MarketQuote::instrumentId)
                .findFirst()
                .orElseGet(() -> all.isEmpty() ? 1L : all.get(0).instrumentId());
    }
}

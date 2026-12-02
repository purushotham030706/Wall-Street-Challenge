package com.wsc.web;

import com.wsc.auth.AuthenticatedUser;
import com.wsc.security.SessionSecurity;
import com.wsc.trading.TradeExecutionService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.UUID;

/**
 * Executes atomic MARKET BUY/SELL orders via TradeExecutionService using BigDecimal arithmetic.
 */
@WebServlet("/app/trade")
public class TradeServlet extends BaseWebServlet {

    private static final Logger LOG = LoggerFactory.getLogger(TradeServlet.class);
    private static final BigDecimal DEFAULT_FEE_RATE = new BigDecimal("0.0005");
    private static final BigDecimal DEFAULT_FEE_MIN = new BigDecimal("1.00");
    private static final int MAX_ORDER_QTY = 1_000_000;

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        AuthenticatedUser user = SessionSecurity.getAuthenticatedUser(req);
        if (user == null) {
            redirect(req, resp, "/login");
            return;
        }

        String returnTo = "/app/portfolio".equals(req.getParameter("returnTo")) ? "/app/portfolio" : "/app/market";
        String side = req.getParameter("side");
        long instrumentId = parsePositiveLong(req.getParameter("instrumentId"));
        BigDecimal quantity = parsePositiveWholeQuantity(req.getParameter("quantity"));

        if (instrumentId <= 0 || quantity == null || (!"BUY".equals(side) && !"SELL".equals(side))) {
            SessionSecurity.setFlashError(req, "Invalid order parameters. Quantity must be a positive whole number.");
            redirect(req, resp, returnTo);
            return;
        }

        AppServices services = AppServices.from(req.getServletContext());
        try {
            String symbol = resolveTradableSymbol(services, instrumentId);
            if (symbol == null) {
                SessionSecurity.setFlashError(req, "Selected instrument is not tradable.");
                redirect(req, resp, returnTo);
                return;
            }

            TradeExecutionService.ExecutionResult result = services.tradeExecutionService().executePlayerMarketOrder(
                    new TradeExecutionService.TradeRequest(
                            user.userId(),
                            "CAREER",
                            instrumentId,
                            side,
                            quantity,
                            UUID.randomUUID().toString(),
                            DEFAULT_FEE_RATE,
                            DEFAULT_FEE_MIN,
                            0));

            if ("FILLED".equals(result.status())) {
                SessionSecurity.setFlashSuccess(
                        req,
                        side + " " + quantity.toPlainString() + " " + symbol
                                + " @ ₹" + result.fillPrice().setScale(2)
                                + " (Fee: ₹" + result.feeAmount().setScale(2)
                                + ", Cash Balance: ₹" + result.walletBalanceAfter().setScale(2) + ")");
            } else {
                String friendly = switch (String.valueOf(result.rejectionReason())) {
                    case "INSUFFICIENT_FUNDS" -> "Order rejected: insufficient cash balance.";
                    case "INSUFFICIENT_HOLDINGS" -> "Order rejected: insufficient share holdings to sell.";
                    case "NO_PRICE_FOR_SESSION" -> "Order rejected: no simulated quote available for current session.";
                    default -> "Order rejected: " + result.rejectionReason();
                };
                SessionSecurity.setFlashError(req, friendly);
            }
        } catch (IllegalStateException ex) {
            SessionSecurity.setFlashError(req, "Create your trading career before placing orders.");
            redirect(req, resp, "/app/home");
            return;
        } catch (SQLException ex) {
            LOG.error("Trade execution error for user_id={}: {}", user.userId(), ex.getMessage());
            SessionSecurity.setFlashError(req, "Trade failed due to a database error. No changes were saved.");
        }

        redirect(req, resp, returnTo);
    }

    private static String resolveTradableSymbol(AppServices services, long instrumentId) throws SQLException {
        return services.transactionManager().inTransaction((Connection conn) -> {
            String sql = "SELECT symbol FROM instrument WHERE id = ? AND is_tradable = 1 AND is_active = 1";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setLong(1, instrumentId);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? rs.getString(1) : null;
                }
            }
        });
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

    private static BigDecimal parsePositiveWholeQuantity(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            long qty = Long.parseLong(raw.trim());
            if (qty < 1 || qty > MAX_ORDER_QTY) {
                return null;
            }
            return BigDecimal.valueOf(qty);
        } catch (NumberFormatException ex) {
            return null;
        }
    }
}

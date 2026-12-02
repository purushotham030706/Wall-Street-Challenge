<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fmt" uri="http://java.sun.com/jsp/jstl/fmt" %>
<c:set var="activeNav" value="portfolio"/>
<c:set var="career" value="${portfolio.career()}"/>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Portfolio | Wall Street Challenge</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/wsc-terminal.css">
</head>
<body>
<%@ include file="/WEB-INF/jsp/fragments/app-nav.jspf" %>

<main class="terminal-container">
    <c:if test="${not empty successMessage}">
        <div class="alert alert-success"><c:out value="${successMessage}"/></div>
    </c:if>
    <c:if test="${not empty errorMessage}">
        <div class="alert alert-error"><c:out value="${errorMessage}"/></div>
    </c:if>

    <div class="toolbar">
        <div>
            <h1 style="margin: 0; font-size: 22px;">Portfolio Valuation</h1>
            <span class="hint">All totals, average cost basis, and P&amp;L computed server-side in Java BigDecimal.</span>
        </div>
        <div class="nav-group">
            <form action="${pageContext.request.contextPath}/app/advance-day" method="post" style="margin:0;">
                <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}'/>">
                <input type="hidden" name="returnTo" value="/app/portfolio">
                <button type="submit" class="btn-secondary">Advance 1 Trading Day &rarr;</button>
            </form>
            <a href="${pageContext.request.contextPath}/app/market" class="btn-buy" style="text-decoration:none; padding: 8px 14px;">Trade Market</a>
        </div>
    </div>

    <div class="kpi-grid">
        <div class="kpi-card">
            <div class="kpi-label">Total Portfolio Value</div>
            <div class="kpi-value">&#8377;<fmt:formatNumber value="${portfolio.totalPortfolioValue()}" type="number" minFractionDigits="2" maxFractionDigits="2"/></div>
        </div>
        <div class="kpi-card">
            <div class="kpi-label">Available Cash</div>
            <div class="kpi-value">&#8377;<fmt:formatNumber value="${portfolio.availableCash()}" type="number" minFractionDigits="2" maxFractionDigits="2"/></div>
        </div>
        <div class="kpi-card">
            <div class="kpi-label">Invested Value</div>
            <div class="kpi-value">&#8377;<fmt:formatNumber value="${portfolio.investedValue()}" type="number" minFractionDigits="2" maxFractionDigits="2"/></div>
        </div>
        <div class="kpi-card">
            <div class="kpi-label">Holdings Value</div>
            <div class="kpi-value">&#8377;<fmt:formatNumber value="${portfolio.holdingsValue()}" type="number" minFractionDigits="2" maxFractionDigits="2"/></div>
        </div>
        <div class="kpi-card">
            <div class="kpi-label">Unrealized P&amp;L</div>
            <div class="kpi-value ${portfolio.unrealizedPnl().signum() >= 0 ? 'pos' : 'neg'}">
                <c:if test="${portfolio.unrealizedPnl().signum() > 0}">+</c:if>&#8377;<fmt:formatNumber value="${portfolio.unrealizedPnl()}" type="number" minFractionDigits="2" maxFractionDigits="2"/>
            </div>
        </div>
        <div class="kpi-card">
            <div class="kpi-label">Realized P&amp;L</div>
            <div class="kpi-value ${portfolio.realizedPnl().signum() >= 0 ? 'pos' : 'neg'}">
                <c:if test="${portfolio.realizedPnl().signum() > 0}">+</c:if>&#8377;<fmt:formatNumber value="${portfolio.realizedPnl()}" type="number" minFractionDigits="2" maxFractionDigits="2"/>
            </div>
        </div>
    </div>

    <section class="panel">
        <h2 style="margin: 0 0 12px; font-size: 16px;">Open Holdings</h2>
        <c:choose>
            <c:when test="${empty portfolio.holdings()}">
                <p class="hint">No holdings yet. Visit the <a href="${pageContext.request.contextPath}/app/market" style="color: var(--wsc-blue);">Market Terminal</a> to execute your first BUY order.</p>
            </c:when>
            <c:otherwise>
                <div class="terminal-table-wrap">
                    <table class="terminal-table">
                        <thead>
                        <tr>
                            <th>Symbol</th>
                            <th>Name</th>
                            <th class="num">Qty</th>
                            <th class="num">Avg Cost (&#8377;)</th>
                            <th class="num">Sim Price (&#8377;)</th>
                            <th class="num">Invested (&#8377;)</th>
                            <th class="num">Current Value (&#8377;)</th>
                            <th class="num">Unrealized P&amp;L</th>
                            <th>Quick Sell</th>
                        </tr>
                        </thead>
                        <tbody>
                        <c:forEach var="h" items="${portfolio.holdings()}">
                            <c:if test="${h.quantity().signum() > 0}">
                                <tr>
                                    <td><strong><c:out value="${h.symbol()}"/></strong></td>
                                    <td><c:out value="${h.name()}"/></td>
                                    <td class="num"><fmt:formatNumber value="${h.quantity()}" type="number" maxFractionDigits="0"/></td>
                                    <td class="num">&#8377;<fmt:formatNumber value="${h.avgBuyPrice()}" type="number" minFractionDigits="2" maxFractionDigits="2"/></td>
                                    <td class="num">&#8377;<fmt:formatNumber value="${h.currentPrice()}" type="number" minFractionDigits="2" maxFractionDigits="2"/></td>
                                    <td class="num">&#8377;<fmt:formatNumber value="${h.investedCost()}" type="number" minFractionDigits="2" maxFractionDigits="2"/></td>
                                    <td class="num">&#8377;<fmt:formatNumber value="${h.currentValue()}" type="number" minFractionDigits="2" maxFractionDigits="2"/></td>
                                    <td class="num ${h.unrealizedPnl().signum() >= 0 ? 'pos' : 'neg'}">
                                        <c:if test="${h.unrealizedPnl().signum() > 0}">+</c:if>&#8377;<fmt:formatNumber value="${h.unrealizedPnl()}" type="number" minFractionDigits="2" maxFractionDigits="2"/>
                                        (<c:if test="${h.unrealizedPnlPct().signum() > 0}">+</c:if><fmt:formatNumber value="${h.unrealizedPnlPct()}" type="number" minFractionDigits="2" maxFractionDigits="2"/>%)
                                    </td>
                                    <td>
                                        <form action="${pageContext.request.contextPath}/app/trade" method="post" class="trade-inline">
                                            <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}'/>">
                                            <input type="hidden" name="instrumentId" value="<c:out value='${h.instrumentId()}'/>">
                                            <input type="hidden" name="returnTo" value="/app/portfolio">
                                            <input type="number" name="quantity" class="qty-box" min="1" max="<fmt:formatNumber value='${h.quantity()}' type='number' maxFractionDigits='0' groupingUsed='false'/>" value="1" required>
                                            <button type="submit" name="side" value="SELL" class="btn-sell">SELL</button>
                                        </form>
                                    </td>
                                </tr>
                            </c:if>
                        </c:forEach>
                        </tbody>
                    </table>
                </div>
            </c:otherwise>
        </c:choose>
    </section>

    <section class="panel">
        <h2 style="margin: 0 0 12px; font-size: 16px;">Recent Executed Trades</h2>
        <c:choose>
            <c:when test="${empty portfolio.recentTrades()}">
                <p class="hint">No trades recorded yet.</p>
            </c:when>
            <c:otherwise>
                <div class="terminal-table-wrap">
                    <table class="terminal-table">
                        <thead>
                        <tr>
                            <th>Trade ID</th>
                            <th>Sim Date</th>
                            <th>Symbol</th>
                            <th>Side</th>
                            <th class="num">Qty</th>
                            <th class="num">Price (&#8377;)</th>
                            <th class="num">Fee (&#8377;)</th>
                            <th class="num">Net Cash Effect (&#8377;)</th>
                            <th class="num">Realized P&amp;L</th>
                        </tr>
                        </thead>
                        <tbody>
                        <c:forEach var="t" items="${portfolio.recentTrades()}">
                            <tr>
                                <td class="num">#<c:out value="${t.tradeId()}"/></td>
                                <td><c:out value="${t.simDate()}"/></td>
                                <td><strong><c:out value="${t.symbol()}"/></strong></td>
                                <td class="${t.side() eq 'BUY' ? 'pos' : 'neg'}"><c:out value="${t.side()}"/></td>
                                <td class="num"><fmt:formatNumber value="${t.quantity()}" type="number" maxFractionDigits="0"/></td>
                                <td class="num">&#8377;<fmt:formatNumber value="${t.price()}" type="number" minFractionDigits="2" maxFractionDigits="2"/></td>
                                <td class="num">&#8377;<fmt:formatNumber value="${t.feeAmount()}" type="number" minFractionDigits="2" maxFractionDigits="2"/></td>
                                <td class="num">&#8377;<fmt:formatNumber value="${t.netCashEffect()}" type="number" minFractionDigits="2" maxFractionDigits="2"/></td>
                                <td class="num">
                                    <c:choose>
                                        <c:when test="${t.realizedPnl() ne null}">
                                            &#8377;<fmt:formatNumber value="${t.realizedPnl()}" type="number" minFractionDigits="2" maxFractionDigits="2"/>
                                        </c:when>
                                        <c:otherwise>-</c:otherwise>
                                    </c:choose>
                                </td>
                            </tr>
                        </c:forEach>
                        </tbody>
                    </table>
                </div>
            </c:otherwise>
        </c:choose>
    </section>
</main>
</body>
</html>

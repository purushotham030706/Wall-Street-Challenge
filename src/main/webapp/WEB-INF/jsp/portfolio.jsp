<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fmt" uri="http://java.sun.com/jsp/jstl/fmt" %>
<c:set var="activeNav" value="portfolio"/>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Portfolio &amp; Analytics | Wall Street Challenge</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/wsc-terminal.css">
</head>
<body>
<%@ include file="/WEB-INF/jsp/fragments/app-nav.jspf" %>

<div class="ws-shell">
    <%@ include file="/WEB-INF/jsp/fragments/app-sidebar.jspf" %>

    <main class="ws-main">
        <c:if test="${not empty successMessage}">
            <div class="alert alert-success"><c:out value="${successMessage}"/></div>
        </c:if>
        <c:if test="${not empty errorMessage}">
            <div class="alert alert-error"><c:out value="${errorMessage}"/></div>
        </c:if>

        <div class="ws-panel" style="margin-bottom: 14px;">
            <div style="display:flex; align-items:center; justify-content:space-between; gap:12px; flex-wrap:wrap;">
                <div>
                    <div class="ws-panel-title" style="font-size: 16px; color: var(--text-primary); text-transform:none; letter-spacing:0;">
                        Portfolio Valuation &amp; Risk Desk
                    </div>
                    <div class="hint" style="margin: 2px 0 0;">
                        Career #<c:out value="${portfolio.career().careerId()}"/> &middot;
                        Sim Date: <span class="mono"><c:out value="${portfolio.career().simDate()}"/></span> &middot;
                        Mark-to-Market in INR
                    </div>
                </div>
                <div style="display:flex; gap:8px; flex-wrap:wrap;">
                    <a href="${pageContext.request.contextPath}/app/market" class="btn-primary" style="text-decoration:none;">Trade in Market</a>
                    <form action="${pageContext.request.contextPath}/app/advance-day" method="post" style="margin:0;">
                        <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}'/>">
                        <input type="hidden" name="returnTo" value="/app/portfolio">
                        <button type="submit" class="btn-amber">Advance 1 Sim Day</button>
                    </form>
                </div>
            </div>
        </div>

        <!-- KPI Strip -->
        <div class="kpi-grid">
            <div class="kpi-card">
                <div class="kpi-label">Total Net Worth</div>
                <div class="kpi-value mono">&#8377;<fmt:formatNumber value="${portfolio.totalPortfolioValue()}" type="number" minFractionDigits="2" maxFractionDigits="2"/></div>
            </div>
            <div class="kpi-card">
                <div class="kpi-label">Available Cash</div>
                <div class="kpi-value mono">&#8377;<fmt:formatNumber value="${portfolio.availableCash()}" type="number" minFractionDigits="2" maxFractionDigits="2"/></div>
            </div>
            <div class="kpi-card">
                <div class="kpi-label">Holdings Value</div>
                <div class="kpi-value mono">&#8377;<fmt:formatNumber value="${portfolio.holdingsValue()}" type="number" minFractionDigits="2" maxFractionDigits="2"/></div>
            </div>
            <div class="kpi-card">
                <div class="kpi-label">Daily P&amp;L</div>
                <div class="kpi-value mono ${portfolio.dailyPnl() >= 0 ? 'pos' : 'neg'}">
                    <c:if test="${portfolio.dailyPnl() >= 0}">+</c:if>&#8377;<fmt:formatNumber value="${portfolio.dailyPnl()}" type="number" minFractionDigits="2" maxFractionDigits="2"/>
                </div>
            </div>
            <div class="kpi-card">
                <div class="kpi-label">Unrealized P&amp;L</div>
                <div class="kpi-value mono ${portfolio.unrealizedPnl() >= 0 ? 'pos' : 'neg'}">
                    <c:if test="${portfolio.unrealizedPnl() >= 0}">+</c:if>&#8377;<fmt:formatNumber value="${portfolio.unrealizedPnl()}" type="number" minFractionDigits="2" maxFractionDigits="2"/>
                </div>
            </div>
            <div class="kpi-card">
                <div class="kpi-label">Realized P&amp;L</div>
                <div class="kpi-value mono ${portfolio.realizedPnl() >= 0 ? 'pos' : 'neg'}">
                    <c:if test="${portfolio.realizedPnl() >= 0}">+</c:if>&#8377;<fmt:formatNumber value="${portfolio.realizedPnl()}" type="number" minFractionDigits="2" maxFractionDigits="2"/>
                </div>
            </div>
        </div>

        <!-- Analytics Row: Equity Curve + Allocation Breakdown -->
        <div class="ws-grid" style="margin-bottom: 14px;">
            <section class="ws-panel">
                <div class="ws-panel-header">
                    <h2 class="ws-panel-title">Simulated Portfolio Performance</h2>
                    <span class="ws-pill ws-pill-sim">SIMULATED PERFORMANCE</span>
                </div>
                <c:choose>
                    <c:when test="${empty portfolio.snapshots()}">
                        <p class="muted" style="margin: 18px 0;">
                            No daily portfolio snapshots recorded yet. Advance 1 simulated day to record your mark-to-market equity curve.
                        </p>
                    </c:when>
                    <c:otherwise>
                        <div id="wsc-equity-chart" style="width: 100%; height: 240px;"></div>
                    </c:otherwise>
                </c:choose>
            </section>

            <section class="ws-panel">
                <div class="ws-panel-header">
                    <h2 class="ws-panel-title">Risk &amp; Exposure Analytics</h2>
                    <span class="ws-pill">SNAPSHOT-BACKED</span>
                </div>
                <div class="kv-line">
                    <span class="muted">Cumulative Return</span>
                    <span class="mono ${portfolio.riskMetrics().cumulativeReturnPct() >= 0 ? 'pos' : 'neg'}">
                        <c:if test="${portfolio.riskMetrics().cumulativeReturnPct() >= 0}">+</c:if><fmt:formatNumber value="${portfolio.riskMetrics().cumulativeReturnPct()}" minFractionDigits="2" maxFractionDigits="2"/>%
                    </span>
                </div>
                <div class="kv-line">
                    <span class="muted">Max Drawdown</span>
                    <span class="mono neg">-<fmt:formatNumber value="${portfolio.riskMetrics().maxDrawdownPct()}" minFractionDigits="2" maxFractionDigits="2"/>%</span>
                </div>
                <div class="kv-line">
                    <span class="muted">Annualized Volatility</span>
                    <span class="mono">
                        <c:choose>
                            <c:when test="${not empty portfolio.riskMetrics().annualizedVolatilityPct()}"><fmt:formatNumber value="${portfolio.riskMetrics().annualizedVolatilityPct()}" minFractionDigits="2" maxFractionDigits="2"/>%</c:when>
                            <c:otherwise>N/A</c:otherwise>
                        </c:choose>
                    </span>
                </div>
                <div class="kv-line">
                    <span class="muted">Sharpe Ratio (Rf=6.5%)</span>
                    <span class="mono">
                        <c:choose>
                            <c:when test="${not empty portfolio.riskMetrics().sharpeRatio()}"><fmt:formatNumber value="${portfolio.riskMetrics().sharpeRatio()}" minFractionDigits="2" maxFractionDigits="2"/></c:when>
                            <c:otherwise>N/A</c:otherwise>
                        </c:choose>
                    </span>
                </div>
                <div class="hint" style="margin:8px 0 12px;"><c:out value="${portfolio.riskMetrics().assumptionNote()}"/></div>

                <div class="ws-panel-title" style="margin-bottom:6px;">Currency Exposure (INR Base)</div>
                <div style="display:flex; flex-direction:column; gap:6px; margin-bottom:12px;">
                    <c:forEach var="ce" items="${portfolio.currencyExposures()}">
                        <div>
                            <div style="display:flex; justify-content:space-between; font-size:11px;">
                                <span class="mono" style="font-weight:700;"><c:out value="${ce.symbol()}"/></span>
                                <span class="mono"><fmt:formatNumber value="${ce.weightPct()}" minFractionDigits="1" maxFractionDigits="1"/>%</span>
                            </div>
                            <div class="alloc-bar-track"><div class="alloc-bar-fill" style="width:${ce.weightPct()}%; background:var(--accent-blue);"></div></div>
                        </div>
                    </c:forEach>
                </div>

                <div class="ws-panel-title" style="margin-bottom:6px;">Allocation by Instrument</div>
                <c:choose>
                    <c:when test="${empty portfolio.allocations()}">
                        <p class="muted" style="margin: 6px 0;">No active equity or ETF positions held.</p>
                    </c:when>
                    <c:otherwise>
                        <div style="display:flex; flex-direction:column; gap:8px;">
                            <c:forEach var="a" items="${portfolio.allocations()}">
                                <div>
                                    <div style="display:flex; justify-content:space-between; font-size:11px;">
                                        <span class="mono" style="font-weight:700;"><c:out value="${a.symbol()}"/></span>
                                        <span class="mono">
                                            &#8377;<fmt:formatNumber value="${a.value()}" type="number" minFractionDigits="0" maxFractionDigits="0"/>
                                            (<fmt:formatNumber value="${a.weightPct()}" type="number" minFractionDigits="1" maxFractionDigits="1"/>%)
                                        </span>
                                    </div>
                                    <div class="alloc-bar-track">
                                        <div class="alloc-bar-fill" style="width: ${a.weightPct()}%;"></div>
                                    </div>
                                </div>
                            </c:forEach>
                        </div>
                    </c:otherwise>
                </c:choose>
            </section>
        </div>

        <!-- Holdings Table -->
        <section class="ws-panel" style="margin-bottom: 14px;">
            <div class="ws-panel-header">
                <h2 class="ws-panel-title">Open Positions (<c:out value="${portfolio.holdings().size()}"/>)</h2>
                <span class="hint" style="margin:0;">Click any symbol to open in Market Terminal</span>
            </div>
            <div class="ws-table-wrap">
                <table class="ws-table">
                    <thead>
                    <tr>
                        <th>Symbol</th>
                        <th>Instrument</th>
                        <th class="num">Qty</th>
                        <th class="num">Avg Cost</th>
                        <th class="num">Last Price</th>
                        <th class="num">Day Chg %</th>
                        <th class="num">Daily P&amp;L</th>
                        <th class="num">Market Value</th>
                        <th class="num">Unrealized P&amp;L</th>
                        <th class="num">Realized P&amp;L</th>
                    </tr>
                    </thead>
                    <tbody>
                    <c:choose>
                        <c:when test="${empty portfolio.holdings()}">
                            <tr>
                                <td colspan="10" class="muted" style="text-align:center; padding: 20px;">
                                    You have no open positions yet. Visit the Market Terminal to place your first trade.
                                </td>
                            </tr>
                        </c:when>
                        <c:otherwise>
                            <c:forEach var="h" items="${portfolio.holdings()}">
                                <tr>
                                    <td>
                                        <a href="${pageContext.request.contextPath}/app/market?instrumentId=${h.instrumentId()}" class="mono" style="color: var(--accent-blue); font-weight:700; text-decoration:none;">
                                            <c:out value="${h.symbol()}"/>
                                        </a>
                                    </td>
                                    <td>
                                        <c:out value="${h.name()}"/>
                                        <span class="muted" style="font-size: 11px;">(<c:out value="${h.exchangeCode()}"/>)</span>
                                    </td>
                                    <td class="num"><fmt:formatNumber value="${h.quantity()}" type="number" maxFractionDigits="0"/></td>
                                    <td class="num">&#8377;<fmt:formatNumber value="${h.avgBuyPrice()}" type="number" minFractionDigits="2" maxFractionDigits="2"/></td>
                                    <td class="num">&#8377;<fmt:formatNumber value="${h.currentPrice()}" type="number" minFractionDigits="2" maxFractionDigits="2"/></td>
                                    <td class="num ${h.dailyChangePct() >= 0 ? 'pos' : 'neg'}">
                                        <c:if test="${h.dailyChangePct() >= 0}">+</c:if><fmt:formatNumber value="${h.dailyChangePct()}" type="number" minFractionDigits="2" maxFractionDigits="2"/>%
                                    </td>
                                    <td class="num ${h.dailyPnl() >= 0 ? 'pos' : 'neg'}">
                                        <c:if test="${h.dailyPnl() >= 0}">+</c:if>&#8377;<fmt:formatNumber value="${h.dailyPnl()}" type="number" minFractionDigits="2" maxFractionDigits="2"/>
                                    </td>
                                    <td class="num">&#8377;<fmt:formatNumber value="${h.currentValue()}" type="number" minFractionDigits="2" maxFractionDigits="2"/></td>
                                    <td class="num ${h.unrealizedPnl() >= 0 ? 'pos' : 'neg'}">
                                        <c:if test="${h.unrealizedPnl() >= 0}">+</c:if>&#8377;<fmt:formatNumber value="${h.unrealizedPnl()}" type="number" minFractionDigits="2" maxFractionDigits="2"/>
                                        (<fmt:formatNumber value="${h.unrealizedPnlPct()}" type="number" minFractionDigits="2" maxFractionDigits="2"/>%)
                                    </td>
                                    <td class="num ${h.realizedPnl() >= 0 ? 'pos' : 'neg'}">
                                        <c:if test="${h.realizedPnl() >= 0}">+</c:if>&#8377;<fmt:formatNumber value="${h.realizedPnl()}" type="number" minFractionDigits="2" maxFractionDigits="2"/>
                                    </td>
                                </tr>
                            </c:forEach>
                        </c:otherwise>
                    </c:choose>
                    </tbody>
                </table>
            </div>
        </section>

        <!-- Recent Trades -->
        <section class="ws-panel">
            <div class="ws-panel-header">
                <h2 class="ws-panel-title">Recent Executed Trades</h2>
                <a href="${pageContext.request.contextPath}/app/history" class="hint" style="margin:0; color: var(--accent-blue); text-decoration:none;">Full Trade History &rarr;</a>
            </div>
            <div class="ws-table-wrap">
                <table class="ws-table">
                    <thead>
                    <tr>
                        <th>Sim Date</th>
                        <th>Symbol</th>
                        <th>Side</th>
                        <th class="num">Qty</th>
                        <th class="num">Fill Price</th>
                        <th class="num">Fee</th>
                        <th class="num">Net Cash Effect</th>
                        <th class="num">Realized P&amp;L</th>
                    </tr>
                    </thead>
                    <tbody>
                    <c:choose>
                        <c:when test="${empty portfolio.recentTrades()}">
                            <tr>
                                <td colspan="8" class="muted" style="text-align:center; padding: 18px;">No trades executed yet.</td>
                            </tr>
                        </c:when>
                        <c:otherwise>
                            <c:forEach var="t" items="${portfolio.recentTrades()}">
                                <tr>
                                    <td class="mono muted"><c:out value="${t.simDate()}"/></td>
                                    <td class="mono" style="font-weight:700;"><c:out value="${t.symbol()}"/></td>
                                    <td class="${t.side() eq 'BUY' ? 'pos' : 'neg'}" style="font-weight:600;"><c:out value="${t.side()}"/></td>
                                    <td class="num"><fmt:formatNumber value="${t.quantity()}" type="number" maxFractionDigits="0"/></td>
                                    <td class="num">&#8377;<fmt:formatNumber value="${t.price()}" type="number" minFractionDigits="2" maxFractionDigits="2"/></td>
                                    <td class="num muted">&#8377;<fmt:formatNumber value="${t.feeAmount()}" type="number" minFractionDigits="2" maxFractionDigits="2"/></td>
                                    <td class="num ${t.netCashEffect() >= 0 ? 'pos' : 'neg'}">
                                        <c:if test="${t.netCashEffect() >= 0}">+</c:if>&#8377;<fmt:formatNumber value="${t.netCashEffect()}" type="number" minFractionDigits="2" maxFractionDigits="2"/>
                                    </td>
                                    <td class="num ${t.realizedPnl() >= 0 ? 'pos' : 'neg'}">
                                        <c:if test="${t.realizedPnl() >= 0}">+</c:if>&#8377;<fmt:formatNumber value="${t.realizedPnl()}" type="number" minFractionDigits="2" maxFractionDigits="2"/>
                                    </td>
                                </tr>
                            </c:forEach>
                        </c:otherwise>
                    </c:choose>
                    </tbody>
                </table>
            </div>
        </section>
    </main>
</div>

<c:if test="${not empty portfolio.snapshots()}">
    <script src="https://unpkg.com/lightweight-charts@4.2.1/dist/lightweight-charts.standalone.production.js"></script>
    <script>
        (function () {
            const container = document.getElementById('wsc-equity-chart');
            if (!container || typeof LightweightCharts === 'undefined') return;
            const points = [
                <c:forEach var="s" items="${portfolio.snapshots()}" varStatus="st">
                { time: '${s.simDate()}', value: ${s.netWorth()} }<c:if test="${!st.last}">,</c:if>
                </c:forEach>
            ];
            const chart = LightweightCharts.createChart(container, {
                layout: { background: { color: '#0f1520' }, textColor: '#8b9bb4', fontFamily: 'JetBrains Mono, monospace' },
                grid: { vertLines: { color: '#1e293b' }, horzLines: { color: '#1e293b' } },
                rightPriceScale: { borderColor: '#1e293b' },
                timeScale: { borderColor: '#1e293b' }
            });
            const series = chart.addAreaSeries({
                lineColor: '#f59e0b',
                topColor: 'rgba(245, 158, 11, 0.28)',
                bottomColor: 'rgba(245, 158, 11, 0.02)',
                lineWidth: 2
            });
            series.setData(points);
            chart.timeScale().fitContent();
            window.addEventListener('resize', () => chart.applyOptions({ width: container.clientWidth }));
        })();
    </script>
</c:if>
</body>
</html>

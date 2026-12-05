<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fmt" uri="http://java.sun.com/jsp/jstl/fmt" %>
<c:set var="publicNav" value="home"/>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Wall Street Challenge | Global &amp; Indian Stock Market Simulator</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/wsc-terminal.css">
</head>
<body>
<%@ include file="/WEB-INF/jsp/fragments/public-nav.jspf" %>

<section class="lp-hero">
    <div class="lp-container">
        <div style="display:flex; gap:8px; flex-wrap:wrap; align-items:center;">
            <span class="ws-pill ws-pill-sim"><span class="ws-pill-live-dot"></span> SIMULATED TRADING PLATFORM</span>
            <span class="ws-pill">INDIA (NSE/BSE) &middot; GLOBAL (NASDAQ/NYSE/LSE/TSE/HKEX)</span>
        </div>

        <h1 class="lp-hero-title">Your Market. Your Strategy. Your Career.</h1>
        <p class="lp-hero-sub">
            Experience the world of financial markets through an intelligent trading simulation.
            Build your portfolio with &#8377;10,00,000 virtual capital, analyze historical and simulated markets,
            and compete against algorithmic trading rivals across global seasons.
        </p>

        <div class="lp-market-grid">
            <div class="lp-market-card">
                <div>
                    <div style="display:flex; justify-content:space-between; align-items:center; margin-bottom:10px;">
                        <span class="ws-pill" style="color:var(--accent-amber); border-color:rgba(245,158,11,0.35);">INDIAN MARKETS</span>
                        <span class="ws-pill ${nseStatus.openNow() ? 'session-pill-open' : 'session-pill-closed'}">
                            NSE: <c:out value="${nseStatus.sessionLabel()}"/> &middot; <c:out value="${nseStatus.localTimeFormatted()}"/>
                        </span>
                    </div>
                    <h2 style="margin:0 0 6px; font-size:18px;">NSE &amp; BSE Equity Workstation</h2>
                    <p class="muted" style="margin:0;">
                        Trade <c:out value="${indiaCount}"/> Indian equities, ETFs, and benchmark indices in INR (&#8377;)
                        with Yahoo Finance historical OHLCV data, SMA/EMA indicators, and atomic settlement.
                    </p>
                </div>
                <div style="display:flex; gap:8px; flex-wrap:wrap;">
                    <a href="${pageContext.request.contextPath}/markets/india" class="btn-amber" style="text-decoration:none;">Explore Indian Markets</a>
                    <a href="${pageContext.request.contextPath}/app/market/india" class="btn-secondary">Launch India Desk &rarr;</a>
                </div>
            </div>

            <div class="lp-market-card global">
                <div>
                    <div style="display:flex; justify-content:space-between; align-items:center; margin-bottom:10px;">
                        <span class="ws-pill" style="color:var(--accent-blue); border-color:rgba(56,189,248,0.35);">GLOBAL MARKETS</span>
                        <span class="ws-pill ${nasdaqStatus.openNow() ? 'session-pill-open' : 'session-pill-closed'}">
                            NASDAQ: <c:out value="${nasdaqStatus.sessionLabel()}"/> &middot; <c:out value="${nasdaqStatus.localTimeFormatted()}"/>
                        </span>
                    </div>
                    <h2 style="margin:0 0 6px; font-size:18px;">Multi-Currency International Desk</h2>
                    <p class="muted" style="margin:0;">
                        Explore <c:out value="${globalCount}"/> international equities, ETFs, and indices across NASDAQ, NYSE, LSE, TSE, and HKEX
                        with live timezone tracking and BigDecimal FX conversion (USD, GBP, JPY, HKD &rarr; INR).
                    </p>
                </div>
                <div style="display:flex; gap:8px; flex-wrap:wrap;">
                    <a href="${pageContext.request.contextPath}/markets/global" class="btn-primary" style="text-decoration:none;">Explore Global Markets</a>
                    <a href="${pageContext.request.contextPath}/app/market/global" class="btn-secondary">Launch Global Desk &rarr;</a>
                </div>
            </div>
        </div>
    </div>
</section>

<!-- Live Market Preview -->
<section class="lp-section">
    <div class="lp-container">
        <div style="display:flex; justify-content:space-between; align-items:flex-end; gap:12px; flex-wrap:wrap; margin-bottom:14px;">
            <div>
                <h2 class="lp-section-title">Market Intelligence Preview</h2>
                <div class="muted">Real stored historical/simulated index prices and FX reference rates &middot; Clearly labelled non-live data</div>
            </div>
            <div style="display:flex; gap:8px; flex-wrap:wrap;">
                <span class="ws-pill">USD/INR: &#8377;<fmt:formatNumber value="${fxRates['USD'].rate()}" minFractionDigits="2" maxFractionDigits="2"/></span>
                <span class="ws-pill">GBP/INR: &#8377;<fmt:formatNumber value="${fxRates['GBP'].rate()}" minFractionDigits="2" maxFractionDigits="2"/></span>
                <span class="ws-pill">JPY/INR: &#8377;<fmt:formatNumber value="${fxRates['JPY'].rate()}" minFractionDigits="3" maxFractionDigits="3"/></span>
                <span class="ws-pill">HKD/INR: &#8377;<fmt:formatNumber value="${fxRates['HKD'].rate()}" minFractionDigits="2" maxFractionDigits="2"/></span>
            </div>
        </div>

        <div class="ws-grid">
            <section class="ws-panel">
                <div class="ws-panel-header" style="flex-wrap:wrap; gap:8px;">
                    <div>
                        <span id="lp-chart-title" class="mono" style="font-weight:700; font-size:14px;">Benchmark Index Preview</span>
                        <span id="lp-chart-meta" class="muted" style="margin-left:8px; font-size:11px;">SIMULATED / HISTORICAL DATA</span>
                    </div>
                    <div style="display:flex; gap:6px; flex-wrap:wrap;">
                        <c:forEach var="idx" items="${indiaIndices}">
                            <button type="button" class="btn-secondary lp-chart-pick" data-id="${idx.instrumentId()}"><c:out value="${idx.symbol()}"/></button>
                        </c:forEach>
                        <c:forEach var="idx" items="${globalIndices}">
                            <button type="button" class="btn-secondary lp-chart-pick" data-id="${idx.instrumentId()}"><c:out value="${idx.symbol()}"/></button>
                        </c:forEach>
                    </div>
                </div>
                <div id="lp-chart-container" style="width:100%; height:310px;"></div>
            </section>

            <div style="display:flex; flex-direction:column; gap:12px;">
                <section class="ws-panel">
                    <div class="ws-panel-header">
                        <h3 class="ws-panel-title">Indian Indices (INR)</h3>
                        <a href="${pageContext.request.contextPath}/markets/india" class="hint" style="margin:0; color:var(--accent-amber); text-decoration:none;">Explore &rarr;</a>
                    </div>
                    <c:forEach var="q" items="${indiaIndices}">
                        <div class="mover-row lp-chart-pick" data-id="${q.instrumentId()}">
                            <div>
                                <div class="mono" style="font-weight:700;"><c:out value="${q.symbol()}"/></div>
                                <div class="muted" style="font-size:11px;"><c:out value="${q.exchangeCode()}"/></div>
                            </div>
                            <div style="text-align:right;">
                                <div class="num">&#8377;<fmt:formatNumber value="${q.currentPrice()}" minFractionDigits="2" maxFractionDigits="2"/></div>
                                <div class="num ${q.dailyChangePct() >= 0 ? 'pos' : 'neg'}" style="font-size:11px;">
                                    <c:if test="${q.dailyChangePct() >= 0}">+</c:if><fmt:formatNumber value="${q.dailyChangePct()}" minFractionDigits="2" maxFractionDigits="2"/>%
                                </div>
                            </div>
                        </div>
                    </c:forEach>
                </section>

                <section class="ws-panel">
                    <div class="ws-panel-header">
                        <h3 class="ws-panel-title">Global Indices</h3>
                        <a href="${pageContext.request.contextPath}/markets/global" class="hint" style="margin:0; color:var(--accent-blue); text-decoration:none;">Explore &rarr;</a>
                    </div>
                    <c:choose>
                        <c:when test="${empty globalIndices}">
                            <p class="muted" style="margin:0;">Run <code>db/seed_global_markets.sql</code> to populate global indices.</p>
                        </c:when>
                        <c:otherwise>
                            <c:forEach var="q" items="${globalIndices}">
                                <div class="mover-row lp-chart-pick" data-id="${q.instrumentId()}">
                                    <div>
                                        <div class="mono" style="font-weight:700;"><c:out value="${q.symbol()}"/></div>
                                        <div class="muted" style="font-size:11px;"><c:out value="${q.exchangeCode()}"/> &middot; <c:out value="${q.currencyCode()}"/></div>
                                    </div>
                                    <div style="text-align:right;">
                                        <div class="num"><fmt:formatNumber value="${q.currentPrice()}" minFractionDigits="2" maxFractionDigits="2"/></div>
                                        <div class="num ${q.dailyChangePct() >= 0 ? 'pos' : 'neg'}" style="font-size:11px;">
                                            <c:if test="${q.dailyChangePct() >= 0}">+</c:if><fmt:formatNumber value="${q.dailyChangePct()}" minFractionDigits="2" maxFractionDigits="2"/>%
                                        </div>
                                    </div>
                                </div>
                            </c:forEach>
                        </c:otherwise>
                    </c:choose>
                </section>
            </div>
        </div>
    </div>
</section>

<!-- Features -->
<section id="features" class="lp-section">
    <div class="lp-container">
        <h2 class="lp-section-title">Platform Capabilities</h2>
        <div class="muted">Built on Java 17, Tomcat 9, JDBC, MySQL 8, and BigDecimal financial arithmetic</div>
        <div class="lp-feature-grid">
            <div class="ws-panel">
                <div class="ws-panel-title" style="margin-bottom:6px; color:var(--accent-amber);">Multi-Market Trading</div>
                <p class="muted" style="margin:0;">Dedicated Indian (NSE/BSE in INR) and Global (NASDAQ/NYSE/LSE/TSE/HKEX) workstations with atomic FX audit trails.</p>
            </div>
            <div class="ws-panel">
                <div class="ws-panel-title" style="margin-bottom:6px; color:var(--accent-blue);">Interactive Technical Analysis</div>
                <p class="muted" style="margin:0;">TradingView Lightweight Charts with OHLCV candlesticks, volume histograms, crosshair readouts, and server-computed SMA 20/50 &amp; EMA 20.</p>
            </div>
            <div class="ws-panel">
                <div class="ws-panel-title" style="margin-bottom:6px; color:var(--market-green);">Algorithmic AI Rivals</div>
                <p class="muted" style="margin:0;">Compete against Momentum, Mean-Reversion, Trend-Following, and Risk-Aware Value AI strategies operating without future-data leakage.</p>
            </div>
            <div class="ws-panel">
                <div class="ws-panel-title" style="margin-bottom:6px;">Portfolio Risk &amp; Analytics</div>
                <p class="muted" style="margin:0;">Track Daily P&amp;L, Unrealized/Realized P&amp;L, Max Drawdown, Annualized Volatility, Sharpe Ratio, Sector &amp; Currency Exposure.</p>
            </div>
            <div class="ws-panel">
                <div class="ws-panel-title" style="margin-bottom:6px;">Competitive Seasons</div>
                <p class="muted" style="margin:0;">Join active trading seasons with isolated career capital, ranked leaderboards, XP progression, and milestone achievements.</p>
            </div>
            <div class="ws-panel">
                <div class="ws-panel-title" style="margin-bottom:6px;">Real History + Live Sim</div>
                <p class="muted" style="margin:0;">Supports listing-to-present Yahoo Finance OHLCV history alongside deterministic day advancement and 3-second Live Sim auto-tick.</p>
            </div>
        </div>
    </div>
</section>

<!-- How It Works -->
<section id="how-it-works" class="lp-section">
    <div class="lp-container">
        <h2 class="lp-section-title">How It Works</h2>
        <div class="lp-steps-grid">
            <div class="lp-step-card"><div class="mono pos">01</div><strong>Create Account</strong><div class="muted" style="font-size:12px;">BCrypt-secured trader profile</div></div>
            <div class="lp-step-card"><div class="mono pos">02</div><strong>Choose Market</strong><div class="muted" style="font-size:12px;">Indian NSE/BSE or Global Desk</div></div>
            <div class="lp-step-card"><div class="mono pos">03</div><strong>Start Career</strong><div class="muted" style="font-size:12px;">&#8377;10,00,000.00 virtual capital</div></div>
            <div class="lp-step-card"><div class="mono pos">04</div><strong>Analyze Charts</strong><div class="muted" style="font-size:12px;">Candlesticks, SMA/EMA, Movers</div></div>
            <div class="lp-step-card"><div class="mono pos">05</div><strong>Execute Orders</strong><div class="muted" style="font-size:12px;">Atomic BUY/SELL &amp; FX conversion</div></div>
            <div class="lp-step-card"><div class="mono pos">06</div><strong>Track Portfolio</strong><div class="muted" style="font-size:12px;">P&amp;L, Drawdown, Sharpe Ratio</div></div>
            <div class="lp-step-card"><div class="mono pos">07</div><strong>Compete &amp; Rank</strong><div class="muted" style="font-size:12px;">Outperform AI rivals in Seasons</div></div>
        </div>
    </div>
</section>

<!-- Leaderboard Preview -->
<section class="lp-section">
    <div class="lp-container">
        <div style="display:flex; justify-content:space-between; align-items:center; margin-bottom:12px;">
            <div>
                <h2 class="lp-section-title">Season Leaderboard Preview</h2>
                <div class="muted">Live database-backed rankings across human careers and AI competitors</div>
            </div>
            <a href="${pageContext.request.contextPath}/leaderboard" class="btn-secondary">Full Leaderboard &rarr;</a>
        </div>
        <div class="ws-panel">
            <div class="ws-table-wrap">
                <table class="ws-table">
                    <thead>
                    <tr>
                        <th>Rank</th>
                        <th>Participant</th>
                        <th>Type</th>
                        <th>Strategy / Role</th>
                        <th class="num">Portfolio Value (INR)</th>
                        <th class="num">Return %</th>
                        <th class="num">Trades</th>
                    </tr>
                    </thead>
                    <tbody>
                    <c:choose>
                        <c:when test="${empty leaderboard}">
                            <tr>
                                <td colspan="7" class="muted" style="text-align:center; padding:18px;">
                                    No active career participants yet. Register and create a career to claim Rank #1.
                                </td>
                            </tr>
                        </c:when>
                        <c:otherwise>
                            <c:forEach var="e" items="${leaderboard}">
                                <tr>
                                    <td class="mono" style="font-weight:700;">#<c:out value="${e.rank()}"/></td>
                                    <td style="font-weight:600;"><c:out value="${e.participantName()}"/></td>
                                    <td><span class="ws-pill"><c:out value="${e.participantType()}"/></span></td>
                                    <td class="mono muted"><c:out value="${e.strategyOrRole()}"/></td>
                                    <td class="num">&#8377;<fmt:formatNumber value="${e.netWorth()}" minFractionDigits="2" maxFractionDigits="2"/></td>
                                    <td class="num ${e.returnPct() >= 0 ? 'pos' : 'neg'}">
                                        <c:if test="${e.returnPct() >= 0}">+</c:if><fmt:formatNumber value="${e.returnPct()}" minFractionDigits="2" maxFractionDigits="2"/>%
                                    </td>
                                    <td class="num muted"><c:out value="${e.tradeCount()}"/></td>
                                </tr>
                            </c:forEach>
                        </c:otherwise>
                    </c:choose>
                    </tbody>
                </table>
            </div>
        </div>
    </div>
</section>

<footer class="lp-footer">
    <div class="lp-container" style="display:flex; justify-content:space-between; flex-wrap:wrap; gap:12px;">
        <div>
            <strong>Wall Street Challenge 2.0</strong> &middot; Simulated Trading Platform (No real-money orders)
        </div>
        <div style="display:flex; gap:16px; flex-wrap:wrap;">
            <a href="${pageContext.request.contextPath}/register" class="lp-nav-link">Create Account</a>
            <a href="${pageContext.request.contextPath}/markets/india" class="lp-nav-link">Indian Markets</a>
            <a href="${pageContext.request.contextPath}/markets/global" class="lp-nav-link">Global Markets</a>
            <a href="${pageContext.request.contextPath}/leaderboard" class="lp-nav-link">Leaderboard</a>
            <a href="${pageContext.request.contextPath}/login" class="lp-nav-link">Login</a>
        </div>
    </div>
</footer>

<script src="https://unpkg.com/lightweight-charts@4.2.1/dist/lightweight-charts.standalone.production.js"></script>
<script>
    (function () {
        const container = document.getElementById("lp-chart-container");
        if (!container || typeof LightweightCharts === "undefined") return;
        const chart = LightweightCharts.createChart(container, {
            layout: { background: { color: "#090d14" }, textColor: "#8b9bb4", fontFamily: "JetBrains Mono, monospace", fontSize: 11 },
            grid: { vertLines: { color: "#141c2b" }, horzLines: { color: "#141c2b" } },
            rightPriceScale: { borderColor: "#1e293b" },
            timeScale: { borderColor: "#1e293b" }
        });
        const candles = chart.addCandlestickSeries({
            upColor: "#22c55e", downColor: "#ef4444",
            borderUpColor: "#22c55e", borderDownColor: "#ef4444",
            wickUpColor: "#22c55e", wickDownColor: "#ef4444"
        });
        async function loadPreview(id) {
            const resp = await fetch("${pageContext.request.contextPath}/api/public-chart-data?instrumentId=" + encodeURIComponent(id) + "&timeframe=3M");
            if (!resp.ok) return;
            const data = await resp.json();
            document.getElementById("lp-chart-title").textContent = data.instrument.symbol + " — " + data.instrument.name;
            document.getElementById("lp-chart-meta").textContent = data.instrument.exchange + " · " + data.availableStartDate + " to " + data.availableEndDate + " · SIMULATED / HISTORICAL DATA";
            candles.setData((data.candles || []).map(c => ({
                time: c.time, open: Number(c.open), high: Number(c.high), low: Number(c.low), close: Number(c.close)
            })));
            chart.timeScale().fitContent();
        }
        document.querySelectorAll(".lp-chart-pick").forEach(el => {
            el.addEventListener("click", () => loadPreview(el.getAttribute("data-id")));
        });
        window.addEventListener("resize", () => chart.applyOptions({ width: container.clientWidth }));
        loadPreview(${previewChartId});
    })();
</script>
</body>
</html>

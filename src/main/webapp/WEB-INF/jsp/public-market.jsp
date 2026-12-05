<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fmt" uri="http://java.sun.com/jsp/jstl/fmt" %>
<c:set var="publicNav" value="${marketScope eq 'GLOBAL' ? 'global' : 'india'}"/>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title><c:out value="${marketScope eq 'GLOBAL' ? 'Global Markets' : 'Indian Markets'}"/> | Wall Street Challenge</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/wsc-terminal.css">
</head>
<body>
<%@ include file="/WEB-INF/jsp/fragments/public-nav.jspf" %>

<main class="lp-container" style="padding-top: 24px; padding-bottom: 40px;">
    <div class="ws-panel" style="margin-bottom: 14px;">
        <div style="display:flex; justify-content:space-between; align-items:center; flex-wrap:wrap; gap:12px;">
            <div>
                <div style="display:flex; gap:8px; align-items:center; margin-bottom:4px;">
                    <span class="ws-pill ws-pill-sim"><span class="ws-pill-live-dot"></span> SIMULATED / HISTORICAL DATA</span>
                    <span class="ws-pill"><c:out value="${quotes.size()}"/> INSTRUMENTS</span>
                </div>
                <h1 style="margin:0; font-size:22px;">
                    <c:choose>
                        <c:when test="${marketScope eq 'GLOBAL'}">Global Markets Explorer (NASDAQ &middot; NYSE &middot; LSE &middot; TSE &middot; HKEX)</c:when>
                        <c:otherwise>Indian Markets Explorer (NSE &middot; BSE)</c:otherwise>
                    </c:choose>
                </h1>
            </div>
            <div style="display:flex; gap:8px; flex-wrap:wrap;">
                <a href="${pageContext.request.contextPath}/app/market/${marketScope eq 'GLOBAL' ? 'global' : 'india'}" class="btn-primary" style="text-decoration:none;">
                    Open <c:out value="${marketScope eq 'GLOBAL' ? 'Global' : 'India'}"/> Trading Workstation &rarr;
                </a>
            </div>
        </div>

        <div style="display:flex; gap:8px; flex-wrap:wrap; margin-top:12px;">
            <c:forEach var="ex" items="${exchanges}">
                <span class="ws-pill ${ex.openNow() ? 'session-pill-open' : 'session-pill-closed'}">
                    <strong><c:out value="${ex.exchangeCode()}"/></strong> (<c:out value="${ex.currencyCode()}"/>) &middot;
                    <c:out value="${ex.sessionLabel()}"/> &middot; <c:out value="${ex.localTimeFormatted()}"/>
                </span>
            </c:forEach>
        </div>
    </div>

    <c:if test="${not empty indices}">
        <div class="indices-strip">
            <c:forEach var="idx" items="${indices}">
                <div class="index-tile pub-chart-pick" data-id="${idx.instrumentId()}">
                    <div>
                        <div class="mono" style="font-weight:700;"><c:out value="${idx.symbol()}"/></div>
                        <div class="muted" style="font-size:11px;"><c:out value="${idx.exchangeCode()}"/> &middot; <c:out value="${idx.currencyCode()}"/></div>
                    </div>
                    <div style="text-align:right;">
                        <div class="num"><fmt:formatNumber value="${idx.currentPrice()}" minFractionDigits="2" maxFractionDigits="2"/></div>
                        <div class="num ${idx.dailyChangePct() >= 0 ? 'pos' : 'neg'}" style="font-size:11px;">
                            <c:if test="${idx.dailyChangePct() >= 0}">+</c:if><fmt:formatNumber value="${idx.dailyChangePct()}" minFractionDigits="2" maxFractionDigits="2"/>%
                        </div>
                    </div>
                </div>
            </c:forEach>
        </div>
    </c:if>

    <div class="ws-grid">
        <section class="ws-panel">
            <div class="ws-panel-header">
                <span id="pub-chart-title" class="mono" style="font-weight:700;">Market Chart</span>
                <span id="pub-chart-meta" class="muted" style="font-size:11px;">Click any instrument below</span>
            </div>
            <div id="pub-chart-container" style="width:100%; height:320px; margin-bottom:14px;"></div>

            <div class="ws-table-wrap" style="max-height:380px; overflow-y:auto;">
                <table class="ws-table">
                    <thead>
                    <tr>
                        <th>Symbol</th>
                        <th>Company</th>
                        <th>Exchange</th>
                        <th>Currency</th>
                        <th>Sector</th>
                        <th class="num">Last Price</th>
                        <th class="num">Chg %</th>
                    </tr>
                    </thead>
                    <tbody>
                    <c:forEach var="q" items="${quotes}">
                        <tr class="pub-chart-pick" data-id="${q.instrumentId()}" style="cursor:pointer;">
                            <td class="mono" style="font-weight:700;"><c:out value="${q.symbol()}"/></td>
                            <td><c:out value="${q.name()}"/></td>
                            <td class="muted"><c:out value="${q.exchangeCode()}"/></td>
                            <td class="mono muted"><c:out value="${q.currencyCode()}"/></td>
                            <td class="muted"><c:out value="${q.sectorName()}"/></td>
                            <td class="num"><fmt:formatNumber value="${q.currentPrice()}" minFractionDigits="2" maxFractionDigits="2"/></td>
                            <td class="num ${q.dailyChangePct() >= 0 ? 'pos' : 'neg'}">
                                <c:if test="${q.dailyChangePct() >= 0}">+</c:if><fmt:formatNumber value="${q.dailyChangePct()}" minFractionDigits="2" maxFractionDigits="2"/>%
                            </td>
                        </tr>
                    </c:forEach>
                    </tbody>
                </table>
            </div>
        </section>

        <div style="display:flex; flex-direction:column; gap:14px;">
            <section class="ws-panel">
                <div class="ws-panel-header">
                    <h2 class="ws-panel-title">FX Reference Rates (to INR)</h2>
                </div>
                <div class="kv-line"><span class="muted">USD / INR</span><span class="mono">&#8377;<fmt:formatNumber value="${fxRates['USD'].rate()}" minFractionDigits="2" maxFractionDigits="4"/></span></div>
                <div class="kv-line"><span class="muted">GBP / INR</span><span class="mono">&#8377;<fmt:formatNumber value="${fxRates['GBP'].rate()}" minFractionDigits="2" maxFractionDigits="4"/></span></div>
                <div class="kv-line"><span class="muted">EUR / INR</span><span class="mono">&#8377;<fmt:formatNumber value="${fxRates['EUR'].rate()}" minFractionDigits="2" maxFractionDigits="4"/></span></div>
                <div class="kv-line"><span class="muted">JPY / INR</span><span class="mono">&#8377;<fmt:formatNumber value="${fxRates['JPY'].rate()}" minFractionDigits="4" maxFractionDigits="4"/></span></div>
                <div class="kv-line"><span class="muted">HKD / INR</span><span class="mono">&#8377;<fmt:formatNumber value="${fxRates['HKD'].rate()}" minFractionDigits="2" maxFractionDigits="4"/></span></div>
            </section>

            <section class="ws-panel">
                <div class="ws-panel-header"><h2 class="ws-panel-title">Top Gainers</h2></div>
                <c:forEach var="m" items="${movers.gainers()}">
                    <div class="mover-row pub-chart-pick" data-id="${m.instrumentId()}">
                        <div>
                            <div class="mono" style="font-weight:700;"><c:out value="${m.symbol()}"/></div>
                            <div class="muted" style="font-size:11px;"><c:out value="${m.exchangeCode()}"/></div>
                        </div>
                        <div class="num pos">+<fmt:formatNumber value="${m.dailyChangePct()}" minFractionDigits="2" maxFractionDigits="2"/>%</div>
                    </div>
                </c:forEach>
            </section>
        </div>
    </div>
</main>

<script src="https://unpkg.com/lightweight-charts@4.2.1/dist/lightweight-charts.standalone.production.js"></script>
<script>
    (function () {
        const container = document.getElementById("pub-chart-container");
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
            document.getElementById("pub-chart-title").textContent = data.instrument.symbol + " — " + data.instrument.name;
            document.getElementById("pub-chart-meta").textContent = data.instrument.exchange + " · " + data.availableStartDate + " to " + data.availableEndDate;
            candles.setData((data.candles || []).map(c => ({
                time: c.time, open: Number(c.open), high: Number(c.high), low: Number(c.low), close: Number(c.close)
            })));
            chart.timeScale().fitContent();
        }
        document.querySelectorAll(".pub-chart-pick").forEach(el => {
            el.addEventListener("click", () => loadPreview(el.getAttribute("data-id")));
        });
        window.addEventListener("resize", () => chart.applyOptions({ width: container.clientWidth }));
        loadPreview(${previewChartId});
    })();
</script>
</body>
</html>

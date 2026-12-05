<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fmt" uri="http://java.sun.com/jsp/jstl/fmt" %>
<c:set var="activeNav" value="${viewMode eq 'watchlist' ? 'watchlist' : (marketScope eq 'GLOBAL' ? 'market-global' : 'market-india')}"/>
<c:set var="nextDir" value="${sortDir eq 'asc' ? 'desc' : 'asc'}"/>
<c:set var="marketPath" value="${marketScope eq 'GLOBAL' ? '/app/market/global' : '/app/market/india'}"/>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Market Workstation | Wall Street Challenge</title>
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

        <!-- Market Desk Switcher & Exchange Session Status Strip -->
        <div class="ws-panel" style="margin-bottom: 14px; padding: 10px 14px;">
            <div style="display:flex; justify-content:space-between; align-items:center; flex-wrap:wrap; gap:10px;">
                <div style="display:flex; gap:8px; align-items:center; flex-wrap:wrap;">
                    <a href="${pageContext.request.contextPath}/app/market/india"
                       class="${marketScope ne 'GLOBAL' ? 'btn-amber' : 'btn-secondary'}" style="text-decoration:none;">
                        India Desk (NSE/BSE &middot; INR)
                    </a>
                    <a href="${pageContext.request.contextPath}/app/market/global"
                       class="${marketScope eq 'GLOBAL' ? 'btn-primary' : 'btn-secondary'}" style="text-decoration:none;">
                        Global Desk (US/UK/JP/HK &middot; Multi-FX)
                    </a>
                </div>
                <div style="display:flex; gap:6px; flex-wrap:wrap; align-items:center;">
                    <c:forEach var="ex" items="${exchangeStatuses}">
                        <span class="ws-pill ${ex.openNow() ? 'session-pill-open' : 'session-pill-closed'}">
                            <strong><c:out value="${ex.exchangeCode()}"/></strong>: <c:out value="${ex.sessionLabel()}"/> (<c:out value="${ex.localTimeFormatted()}"/>)
                        </span>
                    </c:forEach>
                </div>
            </div>
        </div>

        <!-- Benchmark Indices Strip -->
        <c:if test="${not empty indices}">
            <div class="indices-strip">
                <c:forEach var="idx" items="${indices}">
                    <div class="index-tile" data-id="${idx.instrumentId()}" title="Click to load ${idx.symbol()} chart">
                        <div>
                            <div class="mono" style="font-weight: 700; font-size: 12px;"><c:out value="${idx.symbol()}"/></div>
                            <div class="muted" style="font-size: 11px;"><c:out value="${idx.exchangeCode()}"/> &middot; INDEX</div>
                        </div>
                        <div style="text-align: right;">
                            <div class="num" style="font-weight: 700; font-size: 13px;">
                                <fmt:formatNumber value="${idx.currentPrice()}" type="number" minFractionDigits="2" maxFractionDigits="2"/>
                            </div>
                            <div class="num ${idx.dailyChangePct() >= 0 ? 'pos' : 'neg'}" style="font-size: 11px;">
                                <c:if test="${idx.dailyChangePct() >= 0}">+</c:if><fmt:formatNumber value="${idx.dailyChangePct()}" type="number" minFractionDigits="2" maxFractionDigits="2"/>%
                            </div>
                        </div>
                    </div>
                </c:forEach>
            </div>
        </c:if>

        <div class="ws-grid">
            <!-- Left Primary Column: Chart + Watchlist / Universe -->
            <div style="display: flex; flex-direction: column; gap: 14px; min-width: 0;">
                <!-- Interactive Candlestick & Indicators Panel -->
                <section class="ws-panel">
                    <div class="chart-header">
                        <div>
                            <div class="chart-symbol-line">
                                <span id="chart-symbol" class="chart-symbol">--</span>
                                <span id="chart-name" class="muted" style="font-size: 13px;">Loading instrument...</span>
                            </div>
                            <div id="chart-meta" class="muted" style="font-size: 11px; margin-top: 2px;">NSE &middot; EQUITY</div>
                            <div id="chart-date-note" class="hint" style="margin: 4px 0 0; color: var(--accent-amber);"></div>
                        </div>
                        <div class="chart-price-readout">
                            <div id="chart-last-price" class="num" style="font-size: 20px; font-weight: 700;">--</div>
                            <div id="chart-change" class="num" style="font-size: 12px;">--</div>
                        </div>
                    </div>

                    <div class="ohlc-bar">
                        <span>T: <strong id="ohlc-t">--</strong></span>
                        <span>O: <strong id="ohlc-o">--</strong></span>
                        <span>H: <strong id="ohlc-h">--</strong></span>
                        <span>L: <strong id="ohlc-l">--</strong></span>
                        <span>C: <strong id="ohlc-c">--</strong></span>
                        <span>V: <strong id="ohlc-v">--</strong></span>
                    </div>

                    <div class="chart-toolbar">
                        <div class="btn-group" role="group" aria-label="Chart Timeframe">
                            <button type="button" class="tf-btn" data-tf="1D">1D</button>
                            <button type="button" class="tf-btn" data-tf="1W">1W</button>
                            <button type="button" class="tf-btn active" data-tf="1M">1M</button>
                            <button type="button" class="tf-btn" data-tf="3M">3M</button>
                            <button type="button" class="tf-btn" data-tf="6M">6M</button>
                            <button type="button" class="tf-btn" data-tf="1Y">1Y</button>
                            <button type="button" class="tf-btn" data-tf="ALL">ALL</button>
                        </div>
                        <div style="display:flex; gap:6px; flex-wrap:wrap; align-items:center;">
                            <label class="ind-toggle"><input type="checkbox" id="ind-sma20" checked> SMA 20</label>
                            <label class="ind-toggle"><input type="checkbox" id="ind-sma50"> SMA 50</label>
                            <label class="ind-toggle"><input type="checkbox" id="ind-ema20"> EMA 20</label>
                            <label class="ind-toggle"><input type="checkbox" id="ind-vol" checked> Volume</label>
                        </div>
                    </div>

                    <div id="wsc-chart-container" style="width: 100%; height: 360px;"></div>
                </section>

                <!-- Searchable, Filterable, Sortable Market Universe / Watchlist -->
                <section class="ws-panel">
                    <div class="ws-panel-header" style="flex-wrap: wrap; gap: 10px;">
                        <div>
                            <h2 class="ws-panel-title">
                                <c:choose>
                                    <c:when test="${viewMode eq 'watchlist'}">Desk Watchlist &amp; Positions</c:when>
                                    <c:when test="${marketScope eq 'GLOBAL'}">Global Market Universe (<c:out value="${quotes.size()}"/>)</c:when>
                                    <c:otherwise>Indian Market Universe (<c:out value="${quotes.size()}"/>)</c:otherwise>
                                </c:choose>
                            </h2>
                        </div>
                        <div style="display:flex; gap:8px; align-items:center; flex-wrap:wrap;">
                            <form action="${pageContext.request.contextPath}${marketPath}" method="get" style="display:flex; gap:6px; align-items:center; flex-wrap:wrap; margin:0;">
                                <c:if test="${viewMode eq 'watchlist'}">
                                    <input type="hidden" name="view" value="watchlist">
                                </c:if>
                                <input type="text" name="q" class="ws-input" style="width: 150px;" placeholder="Symbol or company..." value="<c:out value='${searchQuery}'/>">
                                <select name="exchange" class="ws-input" style="width: auto;">
                                    <option value="ALL" ${exchangeFilter eq 'ALL' ? 'selected' : ''}>All Exchanges</option>
                                    <c:choose>
                                        <c:when test="${marketScope eq 'GLOBAL'}">
                                            <option value="NASDAQ" ${exchangeFilter eq 'NASDAQ' ? 'selected' : ''}>NASDAQ</option>
                                            <option value="NYSE" ${exchangeFilter eq 'NYSE' ? 'selected' : ''}>NYSE</option>
                                            <option value="LSE" ${exchangeFilter eq 'LSE' ? 'selected' : ''}>LSE</option>
                                            <option value="TSE" ${exchangeFilter eq 'TSE' ? 'selected' : ''}>TSE</option>
                                            <option value="HKEX" ${exchangeFilter eq 'HKEX' ? 'selected' : ''}>HKEX</option>
                                        </c:when>
                                        <c:otherwise>
                                            <option value="NSE" ${exchangeFilter eq 'NSE' ? 'selected' : ''}>NSE</option>
                                            <option value="BSE" ${exchangeFilter eq 'BSE' ? 'selected' : ''}>BSE</option>
                                        </c:otherwise>
                                    </c:choose>
                                </select>
                                <select name="type" class="ws-input" style="width: auto;">
                                    <option value="ALL" ${typeFilter eq 'ALL' ? 'selected' : ''}>All Types</option>
                                    <option value="EQUITY" ${typeFilter eq 'EQUITY' ? 'selected' : ''}>Equity</option>
                                    <option value="ETF" ${typeFilter eq 'ETF' ? 'selected' : ''}>ETF</option>
                                    <option value="INDEX" ${typeFilter eq 'INDEX' ? 'selected' : ''}>Index</option>
                                </select>
                                <select name="sector" class="ws-input" style="width: auto;">
                                    <option value="ALL" ${sectorFilter eq 'ALL' ? 'selected' : ''}>All Sectors</option>
                                    <c:forEach var="sec" items="${sectors}">
                                        <option value="<c:out value='${sec}'/>" ${sectorFilter eq sec ? 'selected' : ''}><c:out value="${sec}"/></option>
                                    </c:forEach>
                                </select>
                                <button type="submit" class="btn-secondary">Filter</button>
                                <a href="${pageContext.request.contextPath}${marketPath}${viewMode eq 'watchlist' ? '?view=watchlist' : ''}" class="btn-secondary">Reset</a>
                            </form>
                            <button type="button" id="live-sim-toggle" class="btn-secondary" title="Auto-advance simulated sessions every 3 seconds">Live Sim: OFF</button>
                            <form action="${pageContext.request.contextPath}/app/advance-day" method="post" style="margin:0;">
                                <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}'/>">
                                <input type="hidden" name="returnTo" value="/app/market">
                                <button type="submit" class="btn-amber">Advance 1 Sim Day</button>
                            </form>
                        </div>
                    </div>

                    <div class="ws-table-wrap" style="max-height: 440px; overflow-y: auto;">
                        <table class="ws-table">
                            <thead>
                            <tr>
                                <th>
                                    <a href="${pageContext.request.contextPath}/app/market?q=${searchQuery}&type=${typeFilter}&sector=${sectorFilter}&sort=symbol&dir=${sortBy eq 'symbol' ? nextDir : 'asc'}${viewMode eq 'watchlist' ? '&view=watchlist' : ''}">
                                        Symbol
                                    </a>
                                </th>
                                <th>Company</th>
                                <th>
                                    <a href="${pageContext.request.contextPath}/app/market?q=${searchQuery}&type=${typeFilter}&sector=${sectorFilter}&sort=sector&dir=${sortBy eq 'sector' ? nextDir : 'asc'}${viewMode eq 'watchlist' ? '&view=watchlist' : ''}">
                                        Sector
                                    </a>
                                </th>
                                <th class="num">
                                    <a href="${pageContext.request.contextPath}/app/market?q=${searchQuery}&type=${typeFilter}&sector=${sectorFilter}&sort=price&dir=${sortBy eq 'price' ? nextDir : 'desc'}${viewMode eq 'watchlist' ? '&view=watchlist' : ''}">
                                        Last (&#8377;)
                                    </a>
                                </th>
                                <th class="num">Chg</th>
                                <th class="num">
                                    <a href="${pageContext.request.contextPath}/app/market?q=${searchQuery}&type=${typeFilter}&sector=${sectorFilter}&sort=change&dir=${sortBy eq 'change' ? nextDir : 'desc'}${viewMode eq 'watchlist' ? '&view=watchlist' : ''}">
                                        Chg %
                                    </a>
                                </th>
                                <th class="num">
                                    <a href="${pageContext.request.contextPath}/app/market?q=${searchQuery}&type=${typeFilter}&sector=${sectorFilter}&sort=volume&dir=${sortBy eq 'volume' ? nextDir : 'desc'}${viewMode eq 'watchlist' ? '&view=watchlist' : ''}">
                                        Volume
                                    </a>
                                </th>
                                <th class="num">Held</th>
                            </tr>
                            </thead>
                            <tbody>
                            <c:choose>
                                <c:when test="${empty quotes}">
                                    <tr>
                                        <td colspan="8" class="muted" style="text-align:center; padding: 20px;">
                                            No instruments matched the current filter.
                                        </td>
                                    </tr>
                                </c:when>
                                <c:otherwise>
                                    <c:forEach var="q" items="${quotes}">
                                        <tr class="watchlist-row ${q.instrumentId() eq selectedInstrumentId ? 'selected-row' : ''}" data-id="${q.instrumentId()}">
                                            <td>
                                                <div class="mono" style="font-weight: 700;"><c:out value="${q.symbol()}"/></div>
                                                <div class="muted" style="font-size: 10px;"><c:out value="${q.exchangeCode()}"/> &middot; <c:out value="${q.instrumentType()}"/></div>
                                            </td>
                                            <td><c:out value="${q.name()}"/></td>
                                            <td class="muted"><c:out value="${q.sectorName()}"/></td>
                                            <td class="num"><fmt:formatNumber value="${q.currentPrice()}" type="number" minFractionDigits="2" maxFractionDigits="2"/></td>
                                            <td class="num ${q.absoluteChange() >= 0 ? 'pos' : 'neg'}">
                                                <c:if test="${q.absoluteChange() >= 0}">+</c:if><fmt:formatNumber value="${q.absoluteChange()}" type="number" minFractionDigits="2" maxFractionDigits="2"/>
                                            </td>
                                            <td class="num ${q.dailyChangePct() >= 0 ? 'pos' : 'neg'}">
                                                <c:if test="${q.dailyChangePct() >= 0}">+</c:if><fmt:formatNumber value="${q.dailyChangePct()}" type="number" minFractionDigits="2" maxFractionDigits="2"/>%
                                            </td>
                                            <td class="num muted"><fmt:formatNumber value="${q.volume()}" type="number" maxFractionDigits="0"/></td>
                                            <td class="num">
                                                <c:choose>
                                                    <c:when test="${q.heldQuantity() > 0}">
                                                        <span class="pos"><fmt:formatNumber value="${q.heldQuantity()}" type="number" maxFractionDigits="0"/></span>
                                                    </c:when>
                                                    <c:otherwise>
                                                        <span class="muted">0</span>
                                                    </c:otherwise>
                                                </c:choose>
                                            </td>
                                        </tr>
                                    </c:forEach>
                                </c:otherwise>
                            </c:choose>
                            </tbody>
                        </table>
                    </div>
                </section>
            </div>

            <!-- Right Rail: Order Ticket, Market Movers, Recent Trades -->
            <div style="display: flex; flex-direction: column; gap: 14px;">
                <!-- Order Entry Ticket -->
                <section class="ws-panel">
                    <div class="ws-panel-header">
                        <h2 class="ws-panel-title">Order Entry</h2>
                        <span class="ws-pill">MARKET</span>
                    </div>

                    <div class="order-tabs">
                        <button type="button" class="order-tab buy active" data-side="BUY">BUY</button>
                        <button type="button" class="order-tab sell" data-side="SELL">SELL</button>
                    </div>

                    <form action="${pageContext.request.contextPath}/app/trade" method="post">
                        <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}'/>">
                        <input type="hidden" name="returnTo" value="/app/market">
                        <input type="hidden" id="order-side-input" name="side" value="BUY">

                        <div class="form-field" style="margin-bottom: 10px;">
                            <label for="order-instrument-select">Instrument</label>
                            <select id="order-instrument-select" name="instrumentId" required>
                                <c:forEach var="tq" items="${allTradableQuotes}">
                                    <c:set var="fxObj" value="${fxRates[tq.currencyCode()]}"/>
                                    <option value="${tq.instrumentId()}"
                                            data-price="${tq.currentPrice()}"
                                            data-held="${tq.heldQuantity()}"
                                            data-ccy="${tq.currencyCode()}"
                                            data-fx="${not empty fxObj ? fxObj.rate() : 1}"
                                            ${tq.instrumentId() eq selectedInstrumentId ? 'selected' : ''}>
                                        <c:out value="${tq.symbol()}"/> (<c:out value="${tq.exchangeCode()}"/>) — <fmt:formatNumber value="${tq.currentPrice()}" type="number" minFractionDigits="2" maxFractionDigits="2"/> <c:out value="${tq.currencyCode()}"/>
                                    </option>
                                </c:forEach>
                            </select>
                        </div>

                        <div class="form-field" style="margin-bottom: 12px;">
                            <label for="order-qty-input">Quantity (Shares)</label>
                            <input id="order-qty-input" name="quantity" type="number" min="1" step="1" value="1" required>
                        </div>

                        <div class="order-summary-box">
                            <div class="kv-line">
                                <span class="muted">Sim Price (Local)</span>
                                <span id="order-sim-price" class="mono">--</span>
                            </div>
                            <div class="kv-line">
                                <span class="muted">FX Rate to INR</span>
                                <span id="order-fx-rate" class="mono">1.0000</span>
                            </div>
                            <div class="kv-line">
                                <span class="muted">Held Qty</span>
                                <span id="order-held-qty" class="mono">0</span>
                            </div>
                            <div class="kv-line">
                                <span class="muted">Est. Value (INR)</span>
                                <span id="order-est-value" class="mono">--</span>
                            </div>
                            <div class="kv-line">
                                <span class="muted">Est. Fee (0.05%)</span>
                                <span id="order-est-fee" class="mono">--</span>
                            </div>
                            <div class="kv-line" style="border-top: 1px solid var(--border-hairline); padding-top: 6px; margin-top: 6px;">
                                <span class="muted">Est. Cash After (INR)</span>
                                <span id="order-est-rem" class="mono" style="font-weight: 700;">--</span>
                            </div>
                        </div>

                        <button type="submit" id="order-submit-btn" class="btn-primary" style="width: 100%;">Execute BUY Order</button>
                    </form>
                </section>

                <!-- Market Movers -->
                <section class="ws-panel">
                    <div class="ws-panel-header">
                        <h2 class="ws-panel-title">Market Movers</h2>
                        <span class="ws-pill">DAILY</span>
                    </div>

                    <div class="mover-tabs">
                        <button type="button" class="mover-tab active" data-target="movers-gainers">Gainers</button>
                        <button type="button" class="mover-tab" data-target="movers-losers">Losers</button>
                        <button type="button" class="mover-tab" data-target="movers-active">Most Active</button>
                    </div>

                    <div id="movers-gainers" class="mover-list active">
                        <c:forEach var="m" items="${movers.gainers()}">
                            <div class="mover-row" data-id="${m.instrumentId()}">
                                <div>
                                    <div class="mono" style="font-weight: 700;"><c:out value="${m.symbol()}"/></div>
                                    <div class="muted" style="font-size: 11px;"><c:out value="${m.sectorName()}"/></div>
                                </div>
                                <div style="text-align: right;">
                                    <div class="num">&#8377;<fmt:formatNumber value="${m.currentPrice()}" type="number" minFractionDigits="2" maxFractionDigits="2"/></div>
                                    <div class="num pos" style="font-size: 11px;">+<fmt:formatNumber value="${m.dailyChangePct()}" type="number" minFractionDigits="2" maxFractionDigits="2"/>%</div>
                                </div>
                            </div>
                        </c:forEach>
                    </div>

                    <div id="movers-losers" class="mover-list">
                        <c:forEach var="m" items="${movers.losers()}">
                            <div class="mover-row" data-id="${m.instrumentId()}">
                                <div>
                                    <div class="mono" style="font-weight: 700;"><c:out value="${m.symbol()}"/></div>
                                    <div class="muted" style="font-size: 11px;"><c:out value="${m.sectorName()}"/></div>
                                </div>
                                <div style="text-align: right;">
                                    <div class="num">&#8377;<fmt:formatNumber value="${m.currentPrice()}" type="number" minFractionDigits="2" maxFractionDigits="2"/></div>
                                    <div class="num neg" style="font-size: 11px;"><fmt:formatNumber value="${m.dailyChangePct()}" type="number" minFractionDigits="2" maxFractionDigits="2"/>%</div>
                                </div>
                            </div>
                        </c:forEach>
                    </div>

                    <div id="movers-active" class="mover-list">
                        <c:forEach var="m" items="${movers.mostActive()}">
                            <div class="mover-row" data-id="${m.instrumentId()}">
                                <div>
                                    <div class="mono" style="font-weight: 700;"><c:out value="${m.symbol()}"/></div>
                                    <div class="muted" style="font-size: 11px;">Vol: <fmt:formatNumber value="${m.volume()}" type="number" maxFractionDigits="0"/></div>
                                </div>
                                <div style="text-align: right;">
                                    <div class="num">&#8377;<fmt:formatNumber value="${m.currentPrice()}" type="number" minFractionDigits="2" maxFractionDigits="2"/></div>
                                    <div class="num ${m.dailyChangePct() >= 0 ? 'pos' : 'neg'}" style="font-size: 11px;">
                                        <c:if test="${m.dailyChangePct() >= 0}">+</c:if><fmt:formatNumber value="${m.dailyChangePct()}" type="number" minFractionDigits="2" maxFractionDigits="2"/>%
                                    </div>
                                </div>
                            </div>
                        </c:forEach>
                    </div>
                </section>

                <!-- Recent Executions -->
                <section class="ws-panel">
                    <div class="ws-panel-header">
                        <h2 class="ws-panel-title">Recent Executions</h2>
                        <a href="${pageContext.request.contextPath}/app/history" class="hint" style="margin:0; color: var(--accent-blue); text-decoration:none;">Full Blotter &rarr;</a>
                    </div>
                    <c:choose>
                        <c:when test="${empty recentTrades}">
                            <p class="muted" style="margin:0;">No trades executed yet.</p>
                        </c:when>
                        <c:otherwise>
                            <div class="ws-table-wrap">
                                <table class="ws-table">
                                    <thead>
                                    <tr>
                                        <th>Symbol</th>
                                        <th>Side</th>
                                        <th class="num">Qty</th>
                                        <th class="num">Fill</th>
                                    </tr>
                                    </thead>
                                    <tbody>
                                    <c:forEach var="t" items="${recentTrades}">
                                        <tr>
                                            <td class="mono" style="font-weight:700;"><c:out value="${t.symbol()}"/></td>
                                            <td class="${t.side() eq 'BUY' ? 'pos' : 'neg'}" style="font-weight:600;"><c:out value="${t.side()}"/></td>
                                            <td class="num"><fmt:formatNumber value="${t.quantity()}" type="number" maxFractionDigits="0"/></td>
                                            <td class="num">&#8377;<fmt:formatNumber value="${t.price()}" type="number" minFractionDigits="2" maxFractionDigits="2"/></td>
                                        </tr>
                                    </c:forEach>
                                    </tbody>
                                </table>
                            </div>
                        </c:otherwise>
                    </c:choose>
                </section>
            </div>
        </div>
    </main>
</div>

<script>
    window.WSC_MARKET_CONFIG = {
        selectedInstrumentId: ${selectedInstrumentId},
        availableCash: ${career.availableCash()},
        marketScope: "${marketScope}",
        chartEndpoint: "${pageContext.request.contextPath}/app/api/chart-data",
        tickEndpoint: "${pageContext.request.contextPath}/app/api/sim-tick",
        csrfToken: "<c:out value='${csrfToken}'/>"
    };
</script>
<script src="https://unpkg.com/lightweight-charts@4.2.1/dist/lightweight-charts.standalone.production.js"></script>
<script src="${pageContext.request.contextPath}/js/wsc-market.js"></script>
</body>
</html>

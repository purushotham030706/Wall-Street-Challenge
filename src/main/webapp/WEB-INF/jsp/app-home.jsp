<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fmt" uri="http://java.sun.com/jsp/jstl/fmt" %>
<c:set var="activeNav" value="home"/>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Overview | Wall Street Challenge</title>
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

        <c:choose>
            <c:when test="${empty career}">
                <section class="ws-panel" style="max-width: 560px; margin: 36px auto;">
                    <div class="ws-panel-header">
                        <h1 class="ws-panel-title">Initialize Trading Career</h1>
                        <span class="ws-pill ws-pill-sim">NSE / BSE SIM</span>
                    </div>
                    <p class="muted" style="margin: 0 0 16px;">
                        Create an isolated CAREER simulation workspace with
                        <strong class="mono">&#8377;10,00,000.00</strong> virtual starting capital,
                        real-time simulated order execution, and daily mark-to-market snapshots.
                    </p>
                    <form action="${pageContext.request.contextPath}/app/career" method="post">
                        <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}'/>">
                        <button type="submit" class="btn-primary">Create Career (&#8377;10,00,000.00)</button>
                    </form>
                </section>
            </c:when>
            <c:otherwise>
                <div class="ws-panel" style="margin-bottom: 14px;">
                    <div style="display:flex; align-items:center; justify-content:space-between; gap:12px; flex-wrap:wrap;">
                        <div>
                            <div class="ws-panel-title" style="font-size: 16px; color: var(--text-primary); text-transform:none; letter-spacing:0;">
                                Career Workstation Overview
                            </div>
                            <div class="hint" style="margin: 2px 0 0;">
                                Career #<c:out value="${career.careerId()}"/> &middot;
                                Status: <strong class="pos"><c:out value="${career.status()}"/></strong> &middot;
                                Sim Date: <span class="mono"><c:out value="${career.simDate()}"/></span>
                            </div>
                        </div>
                        <div style="display:flex; gap:8px; flex-wrap:wrap;">
                            <a href="${pageContext.request.contextPath}/app/market" class="btn-primary" style="text-decoration:none;">Open Market Terminal</a>
                            <a href="${pageContext.request.contextPath}/app/portfolio" class="btn-secondary">View Portfolio</a>
                            <form action="${pageContext.request.contextPath}/app/advance-day" method="post" style="margin:0;">
                                <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}'/>">
                                <input type="hidden" name="returnTo" value="/app/home">
                                <button type="submit" class="btn-amber">Advance 1 Sim Day</button>
                            </form>
                        </div>
                    </div>
                </div>

                <div class="kpi-grid" style="margin-bottom: 14px;">
                    <div class="kpi-card">
                        <div class="kpi-label">Available Cash</div>
                        <div class="kpi-value mono">&#8377;<fmt:formatNumber value="${career.availableCash()}" type="number" minFractionDigits="2" maxFractionDigits="2"/></div>
                    </div>
                    <div class="kpi-card">
                        <div class="kpi-label">Starting Capital</div>
                        <div class="kpi-value mono">&#8377;<fmt:formatNumber value="${career.startingBalance()}" type="number" minFractionDigits="2" maxFractionDigits="2"/></div>
                    </div>
                    <div class="kpi-card">
                        <div class="kpi-label">Simulated Session</div>
                        <div class="kpi-value mono"><c:out value="${career.simDate()}"/></div>
                    </div>
                    <div class="kpi-card">
                        <div class="kpi-label">Investor Level</div>
                        <div class="kpi-value mono">LV <c:out value="${career.levelNo()}"/></div>
                    </div>
                </div>

                <div class="ws-grid" style="grid-template-columns: repeat(3, minmax(0, 1fr));">
                    <section class="ws-panel">
                        <div class="ws-panel-header">
                            <h2 class="ws-panel-title">Market Desk</h2>
                            <span class="ws-pill">170+ NSE/BSE</span>
                        </div>
                        <p class="muted" style="margin: 0 0 12px;">
                            Analyze interactive candlestick charts with SMA/EMA overlays, filter by sector, and execute BUY or SELL orders.
                        </p>
                        <a href="${pageContext.request.contextPath}/app/market" class="btn-secondary">Launch Markets &rarr;</a>
                    </section>

                    <section class="ws-panel">
                        <div class="ws-panel-header">
                            <h2 class="ws-panel-title">Portfolio &amp; Risk</h2>
                            <span class="ws-pill">MTM</span>
                        </div>
                        <p class="muted" style="margin: 0 0 12px;">
                            Track daily P&amp;L, unrealized/realized returns, instrument allocation weights, and historical simulated equity curve.
                        </p>
                        <a href="${pageContext.request.contextPath}/app/portfolio" class="btn-secondary">Open Portfolio &rarr;</a>
                    </section>

                    <section class="ws-panel">
                        <div class="ws-panel-header">
                            <h2 class="ws-panel-title">Blotter &amp; Audit</h2>
                            <span class="ws-pill">LEDGER</span>
                        </div>
                        <p class="muted" style="margin: 0 0 12px;">
                            Inspect submitted orders, executed fill prices, brokerage fees, net cash impacts, and career achievements.
                        </p>
                        <div style="display:flex; gap:8px;">
                            <a href="${pageContext.request.contextPath}/app/orders" class="btn-secondary">Orders</a>
                            <a href="${pageContext.request.contextPath}/app/history" class="btn-secondary">Trades</a>
                            <a href="${pageContext.request.contextPath}/app/achievements" class="btn-secondary">Badges</a>
                        </div>
                    </section>
                </div>
            </c:otherwise>
        </c:choose>
    </main>
</div>
</body>
</html>

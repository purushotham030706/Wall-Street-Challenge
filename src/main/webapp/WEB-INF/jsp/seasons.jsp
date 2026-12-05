<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fmt" uri="http://java.sun.com/jsp/jstl/fmt" %>
<c:set var="activeNav" value="seasons"/>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Seasons &amp; AI Competitors | Wall Street Challenge</title>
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

        <section class="ws-panel" style="margin-bottom: 14px;">
            <div style="display:flex; justify-content:space-between; align-items:center; flex-wrap:wrap; gap:12px;">
                <div>
                    <div class="ws-panel-title" style="font-size:16px; color:var(--text-primary); text-transform:none;">
                        <c:choose>
                            <c:when test="${not empty activeSeason}"><c:out value="${activeSeason.name()}"/></c:when>
                            <c:otherwise>Competitive Trading Seasons</c:otherwise>
                        </c:choose>
                    </div>
                    <div class="hint" style="margin:2px 0 0;">
                        <c:choose>
                            <c:when test="${not empty activeSeason}">
                                Season #<c:out value="${activeSeason.seasonNo()}"/> &middot;
                                Window: <span class="mono"><c:out value="${activeSeason.startDate()}"/></span> to <span class="mono"><c:out value="${activeSeason.endDate()}"/></span> &middot;
                                Status: <strong class="pos"><c:out value="${activeSeason.status()}"/></strong>
                            </c:when>
                            <c:otherwise>Run <code>db/seed_global_markets.sql</code> to initialize Season 1.</c:otherwise>
                        </c:choose>
                    </div>
                </div>
                <div style="display:flex; gap:8px;">
                    <form action="${pageContext.request.contextPath}/app/seasons" method="post" style="margin:0;">
                        <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}'/>">
                        <button type="submit" class="btn-primary">Join Active Season</button>
                    </form>
                    <form action="${pageContext.request.contextPath}/app/advance-day" method="post" style="margin:0;">
                        <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}'/>">
                        <input type="hidden" name="returnTo" value="/app/seasons">
                        <button type="submit" class="btn-amber">Advance 1 Sim Day (Run AI)</button>
                    </form>
                </div>
            </div>
        </section>

        <!-- AI Competitors -->
        <section class="ws-panel" style="margin-bottom: 14px;">
            <div class="ws-panel-header">
                <h2 class="ws-panel-title">AI Algorithmic Competitors (Same Sim Rules, Zero Future Leakage)</h2>
                <span class="ws-pill"><c:out value="${aiCompetitors.size()}"/> ACTIVE RIVALS</span>
            </div>
            <div class="kpi-grid" style="grid-template-columns: repeat(auto-fit, minmax(220px, 1fr)); margin-bottom: 0;">
                <c:forEach var="ai" items="${aiCompetitors}">
                    <div class="kpi-card">
                        <div style="display:flex; justify-content:space-between; align-items:center; margin-bottom:4px;">
                            <strong class="mono" style="font-size:12px;"><c:out value="${ai.name()}"/></strong>
                            <span class="ws-pill"><c:out value="${ai.riskTolerance()}"/></span>
                        </div>
                        <div class="muted" style="font-size:11px; margin-bottom:8px;">Strategy: <span class="mono"><c:out value="${ai.strategyCode()}"/></span></div>
                        <div class="kpi-value mono" style="font-size:15px;">&#8377;<fmt:formatNumber value="${ai.netWorth()}" minFractionDigits="2" maxFractionDigits="2"/></div>
                        <div class="mono ${ai.returnPct() >= 0 ? 'pos' : 'neg'}" style="font-size:12px; margin-top:2px;">
                            <c:if test="${ai.returnPct() >= 0}">+</c:if><fmt:formatNumber value="${ai.returnPct()}" minFractionDigits="2" maxFractionDigits="2"/>%
                        </div>
                        <p class="muted" style="margin:8px 0 0; font-size:11px;"><c:out value="${ai.description()}"/></p>
                    </div>
                </c:forEach>
            </div>
        </section>

        <div class="ws-grid">
            <!-- Season Leaderboard -->
            <section class="ws-panel">
                <div class="ws-panel-header">
                    <h2 class="ws-panel-title">Live Standings (Players vs AI Rivals)</h2>
                </div>
                <div class="ws-table-wrap">
                    <table class="ws-table">
                        <thead>
                        <tr>
                            <th>Rank</th>
                            <th>Participant</th>
                            <th>Type</th>
                            <th>Strategy</th>
                            <th class="num">Net Worth (INR)</th>
                            <th class="num">Return %</th>
                            <th class="num">Trades</th>
                        </tr>
                        </thead>
                        <tbody>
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
                        </tbody>
                    </table>
                </div>
            </section>

            <!-- AI Decision Log -->
            <section class="ws-panel">
                <div class="ws-panel-header">
                    <h2 class="ws-panel-title">Recent AI Decisions</h2>
                    <span class="ws-pill">AUDIT LOG</span>
                </div>
                <c:choose>
                    <c:when test="${empty aiDecisions}">
                        <p class="muted" style="margin:0;">Advance 1 simulated day to trigger AI strategy evaluation and decision logging.</p>
                    </c:when>
                    <c:otherwise>
                        <div class="ws-table-wrap" style="max-height:420px; overflow-y:auto;">
                            <table class="ws-table">
                                <thead>
                                <tr>
                                    <th>Date</th>
                                    <th>Rival</th>
                                    <th>Sym</th>
                                    <th>Action</th>
                                    <th>Rationale</th>
                                </tr>
                                </thead>
                                <tbody>
                                <c:forEach var="d" items="${aiDecisions}">
                                    <tr>
                                        <td class="mono muted"><c:out value="${d.simDate()}"/></td>
                                        <td style="font-weight:600;"><c:out value="${d.personaName()}"/></td>
                                        <td class="mono"><c:out value="${d.symbol()}"/></td>
                                        <td class="${d.decision() eq 'BUY' ? 'pos' : (d.decision() eq 'SELL' ? 'neg' : 'muted')}" style="font-weight:700;"><c:out value="${d.decision()}"/></td>
                                        <td class="muted" style="font-size:11px;"><c:out value="${d.rationale()}"/></td>
                                    </tr>
                                </c:forEach>
                                </tbody>
                            </table>
                        </div>
                    </c:otherwise>
                </c:choose>
            </section>
        </div>
    </main>
</div>
</body>
</html>

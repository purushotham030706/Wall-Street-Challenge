<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fmt" uri="http://java.sun.com/jsp/jstl/fmt" %>
<c:set var="publicNav" value="leaderboard"/>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Leaderboard | Wall Street Challenge</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/wsc-terminal.css">
</head>
<body>
<%@ include file="/WEB-INF/jsp/fragments/public-nav.jspf" %>

<main class="lp-container" style="padding-top: 24px; padding-bottom: 40px;">
    <section class="ws-panel">
        <div class="ws-panel-header" style="flex-wrap:wrap; gap:12px;">
            <div>
                <h1 style="margin:0; font-size:20px;">Competitive Season Leaderboard</h1>
                <div class="muted">
                    <c:choose>
                        <c:when test="${not empty activeSeason}">
                            <c:out value="${activeSeason.name()}"/> &middot; Window: <c:out value="${activeSeason.startDate()}"/> to <c:out value="${activeSeason.endDate()}"/> &middot; Status: <strong class="pos"><c:out value="${activeSeason.status()}"/></strong>
                        </c:when>
                        <c:otherwise>Open Career Rankings (Human Traders &amp; AI Competitors)</c:otherwise>
                    </c:choose>
                </div>
            </div>
            <a href="${pageContext.request.contextPath}/app/seasons" class="btn-primary" style="text-decoration:none;">Manage Season &amp; AI Rivals &rarr;</a>
        </div>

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
                            <td colspan="7" class="muted" style="text-align:center; padding:24px;">
                                No active participants yet. Register and create a career to enter the rankings.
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
    </section>
</main>
</body>
</html>

<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="activeNav" value="achievements"/>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Achievements | Wall Street Challenge</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/wsc-terminal.css">
</head>
<body>
<%@ include file="/WEB-INF/jsp/fragments/app-nav.jspf" %>

<div class="ws-shell">
    <%@ include file="/WEB-INF/jsp/fragments/app-sidebar.jspf" %>

    <main class="ws-main">
        <section class="ws-panel">
            <div class="ws-panel-header">
                <div>
                    <h1 class="ws-panel-title" style="font-size: 15px; color: var(--text-primary);">Career Milestones &amp; Achievements</h1>
                    <div class="hint" style="margin:2px 0 0;">Career #<c:out value="${career.careerId()}"/> &middot; Level <c:out value="${career.levelNo()}"/></div>
                </div>
                <a href="${pageContext.request.contextPath}/app/portfolio" class="btn-secondary">Back to Portfolio</a>
            </div>

            <div class="kpi-grid" style="grid-template-columns: repeat(auto-fit, minmax(260px, 1fr)); margin-bottom: 0;">
                <c:forEach var="a" items="${achievements}">
                    <div class="kpi-card" style="border-color: ${a.unlocked() ? 'var(--accent-amber)' : 'var(--border-hairline)'};">
                        <div style="display:flex; justify-content:space-between; align-items:center; margin-bottom: 6px;">
                            <span class="mono" style="font-weight:700; font-size:12px;"><c:out value="${a.name()}"/></span>
                            <span class="ws-pill ${a.unlocked() ? 'ws-pill-sim' : ''}">
                                <c:choose>
                                    <c:when test="${a.unlocked()}">UNLOCKED</c:when>
                                    <c:otherwise>LOCKED</c:otherwise>
                                </c:choose>
                            </span>
                        </div>
                        <p class="muted" style="margin: 0 0 8px; font-size: 12px;"><c:out value="${a.description()}"/></p>
                        <div class="mono" style="font-size: 11px; color: var(--accent-amber);">+<c:out value="${a.xpReward()}"/> XP</div>
                    </div>
                </c:forEach>
            </div>
        </section>
    </main>
</div>
</body>
</html>

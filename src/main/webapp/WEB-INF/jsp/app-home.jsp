<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fmt" uri="http://java.sun.com/jsp/jstl/fmt" %>
<c:set var="activeNav" value="home"/>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Trader Dashboard | Wall Street Challenge</title>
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

    <c:choose>
        <c:when test="${empty career}">
            <section class="panel" style="max-width: 620px; margin: 28px auto;">
                <h1 style="margin: 0 0 10px; font-size: 22px;">Start Your Trading Career</h1>
                <p class="subtitle" style="margin-bottom: 18px;">
                    Initialize an isolated CAREER simulation on the NSE simulated market with
                    <strong>&#8377;10,00,000.00</strong> virtual starting capital.
                </p>
                <form action="${pageContext.request.contextPath}/app/career" method="post">
                    <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}'/>">
                    <button type="submit" class="btn-primary">Create Career (&#8377;10,00,000 Starting Capital)</button>
                </form>
            </section>
        </c:when>
        <c:otherwise>
            <div class="toolbar">
                <div>
                    <h1 style="margin: 0; font-size: 22px;">Career Command Center</h1>
                    <span class="hint">Career #<c:out value="${career.careerId()}"/> &middot; Status: <c:out value="${career.status()}"/></span>
                </div>
                <div class="nav-group">
                    <a href="${pageContext.request.contextPath}/app/market" class="btn-buy" style="text-decoration:none; padding: 9px 16px;">Open Market Terminal</a>
                    <a href="${pageContext.request.contextPath}/app/portfolio" class="btn-secondary" style="padding: 9px 16px;">View Portfolio</a>
                </div>
            </div>

            <div class="kpi-grid">
                <div class="kpi-card">
                    <div class="kpi-label">Available Cash</div>
                    <div class="kpi-value">&#8377;<fmt:formatNumber value="${career.availableCash()}" type="number" minFractionDigits="2" maxFractionDigits="2"/></div>
                </div>
                <div class="kpi-card">
                    <div class="kpi-label">Starting Capital</div>
                    <div class="kpi-value">&#8377;<fmt:formatNumber value="${career.startingBalance()}" type="number" minFractionDigits="2" maxFractionDigits="2"/></div>
                </div>
                <div class="kpi-card">
                    <div class="kpi-label">Simulated Date</div>
                    <div class="kpi-value"><c:out value="${career.simDate()}"/></div>
                </div>
                <div class="kpi-card">
                    <div class="kpi-label">Investor Level</div>
                    <div class="kpi-value">Lv <c:out value="${career.levelNo()}"/></div>
                </div>
            </div>
        </c:otherwise>
    </c:choose>
</main>
</body>
</html>

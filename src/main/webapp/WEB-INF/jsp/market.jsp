<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fmt" uri="http://java.sun.com/jsp/jstl/fmt" %>
<c:set var="activeNav" value="market"/>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Market Terminal | Wall Street Challenge</title>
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

    <section class="panel">
        <div class="toolbar">
            <div>
                <h1 style="margin: 0; font-size: 20px;">Market Watchlist</h1>
                <span class="hint">Deterministic quotes for <c:out value="${career.simDate()}"/> &middot; Market orders execute in BigDecimal with 0.05% fee (min &#8377;1.00).</span>
            </div>
            <form action="${pageContext.request.contextPath}/app/advance-day" method="post" style="margin:0;">
                <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}'/>">
                <input type="hidden" name="returnTo" value="/app/market">
                <button type="submit" class="btn-secondary">Advance 1 Trading Day &rarr;</button>
            </form>
        </div>

        <form action="${pageContext.request.contextPath}/app/market" method="get" class="toolbar" style="margin-bottom: 12px;">
            <div class="nav-group">
                <input type="text" name="q" class="input-compact" value="<c:out value='${searchQuery}'/>" placeholder="Search symbol or company...">
                <select name="type" class="input-compact">
                    <option value="ALL" ${typeFilter eq 'ALL' ? 'selected' : ''}>All Instruments (52)</option>
                    <option value="EQUITY" ${typeFilter eq 'EQUITY' ? 'selected' : ''}>Equities (40)</option>
                    <option value="ETF" ${typeFilter eq 'ETF' ? 'selected' : ''}>ETFs (10)</option>
                    <option value="INDEX" ${typeFilter eq 'INDEX' ? 'selected' : ''}>Indices (2)</option>
                </select>
                <button type="submit" class="btn-secondary">Filter</button>
                <c:if test="${not empty searchQuery or (not empty typeFilter and typeFilter ne 'ALL')}">
                    <a href="${pageContext.request.contextPath}/app/market" class="btn-secondary">Reset</a>
                </c:if>
            </div>
            <span class="hint">Showing <c:out value="${quotes.size()}"/> instruments</span>
        </form>

        <div class="terminal-table-wrap">
            <table class="terminal-table">
                <thead>
                <tr>
                    <th>Symbol</th>
                    <th>Company / Name</th>
                    <th>Type</th>
                    <th>Sector</th>
                    <th class="num">Price (&#8377;)</th>
                    <th class="num">Day Chg %</th>
                    <th class="num">Held</th>
                    <th>Market Order</th>
                </tr>
                </thead>
                <tbody>
                <c:forEach var="q" items="${quotes}">
                    <tr>
                        <td><strong><c:out value="${q.symbol()}"/></strong> <span class="hint" style="display:inline;"><c:out value="${q.exchangeCode()}"/></span></td>
                        <td><c:out value="${q.name()}"/></td>
                        <td><span class="terminal-badge"><c:out value="${q.instrumentType()}"/></span></td>
                        <td><c:out value="${q.sectorName()}"/></td>
                        <td class="num">&#8377;<fmt:formatNumber value="${q.currentPrice()}" type="number" minFractionDigits="2" maxFractionDigits="2"/></td>
                        <td class="num ${q.dailyChangePct().signum() >= 0 ? 'pos' : 'neg'}">
                            <c:if test="${q.dailyChangePct().signum() > 0}">+</c:if><fmt:formatNumber value="${q.dailyChangePct()}" type="number" minFractionDigits="2" maxFractionDigits="2"/>%
                        </td>
                        <td class="num"><fmt:formatNumber value="${q.heldQuantity()}" type="number" maxFractionDigits="0"/></td>
                        <td>
                            <c:choose>
                                <c:when test="${q.tradable()}">
                                    <form action="${pageContext.request.contextPath}/app/trade" method="post" class="trade-inline">
                                        <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}'/>">
                                        <input type="hidden" name="instrumentId" value="<c:out value='${q.instrumentId()}'/>">
                                        <input type="hidden" name="returnTo" value="/app/market">
                                        <input type="number" name="quantity" class="qty-box" min="1" max="1000000" value="1" required>
                                        <button type="submit" name="side" value="BUY" class="btn-buy">BUY</button>
                                        <c:if test="${q.heldQuantity().signum() > 0}">
                                            <button type="submit" name="side" value="SELL" class="btn-sell">SELL</button>
                                        </c:if>
                                    </form>
                                </c:when>
                                <c:otherwise>
                                    <span class="hint">Benchmark Index</span>
                                </c:otherwise>
                            </c:choose>
                        </td>
                    </tr>
                </c:forEach>
                </tbody>
            </table>
        </div>
    </section>
</main>
</body>
</html>

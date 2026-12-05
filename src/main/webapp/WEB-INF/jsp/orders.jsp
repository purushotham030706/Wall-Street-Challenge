<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fmt" uri="http://java.sun.com/jsp/jstl/fmt" %>
<c:set var="activeNav" value="orders"/>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Order Blotter | Wall Street Challenge</title>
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
                    <h1 class="ws-panel-title" style="font-size: 15px; color: var(--text-primary);">Order Blotter</h1>
                    <div class="hint" style="margin:2px 0 0;">Career #<c:out value="${career.careerId()}"/> &middot; All submitted simulated orders</div>
                </div>
                <a href="${pageContext.request.contextPath}/app/market" class="btn-secondary">Back to Market</a>
            </div>

            <div class="ws-table-wrap">
                <table class="ws-table">
                    <thead>
                    <tr>
                        <th>Order ID</th>
                        <th>Sim Date</th>
                        <th>Symbol</th>
                        <th>Side</th>
                        <th>Type</th>
                        <th class="num">Qty</th>
                        <th class="num">Avg Fill</th>
                        <th class="num">Fee</th>
                        <th>Status</th>
                        <th>Notes</th>
                    </tr>
                    </thead>
                    <tbody>
                    <c:choose>
                        <c:when test="${empty orders}">
                            <tr>
                                <td colspan="10" class="muted" style="text-align:center; padding: 20px;">No orders submitted yet.</td>
                            </tr>
                        </c:when>
                        <c:otherwise>
                            <c:forEach var="o" items="${orders}">
                                <tr>
                                    <td class="mono muted">#<c:out value="${o.orderId()}"/></td>
                                    <td class="mono muted"><c:out value="${o.simDate()}"/></td>
                                    <td class="mono" style="font-weight:700;"><c:out value="${o.symbol()}"/></td>
                                    <td class="${o.side() eq 'BUY' ? 'pos' : 'neg'}" style="font-weight:600;"><c:out value="${o.side()}"/></td>
                                    <td class="muted"><c:out value="${o.orderType()}"/></td>
                                    <td class="num"><fmt:formatNumber value="${o.quantity()}" type="number" maxFractionDigits="0"/></td>
                                    <td class="num">&#8377;<fmt:formatNumber value="${o.avgFillPrice()}" type="number" minFractionDigits="2" maxFractionDigits="2"/></td>
                                    <td class="num muted">&#8377;<fmt:formatNumber value="${o.feeTotal()}" type="number" minFractionDigits="2" maxFractionDigits="2"/></td>
                                    <td>
                                        <span class="ws-pill ${o.status() eq 'FILLED' ? 'pos' : 'neg'}"><c:out value="${o.status()}"/></span>
                                    </td>
                                    <td class="muted"><c:out value="${empty o.rejectionReason() ? '-' : o.rejectionReason()}"/></td>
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
</body>
</html>

<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fmt" uri="http://java.sun.com/jsp/jstl/fmt" %>
<c:set var="activeNav" value="history"/>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Trade History | Wall Street Challenge</title>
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
                    <h1 class="ws-panel-title" style="font-size: 15px; color: var(--text-primary);">Executed Trade History</h1>
                    <div class="hint" style="margin:2px 0 0;">Career #<c:out value="${career.careerId()}"/> &middot; Complete execution ledger</div>
                </div>
                <a href="${pageContext.request.contextPath}/app/market" class="btn-secondary">Back to Market</a>
            </div>

            <div class="ws-table-wrap">
                <table class="ws-table">
                    <thead>
                    <tr>
                        <th>Trade ID</th>
                        <th>Sim Date</th>
                        <th>Symbol</th>
                        <th>Side</th>
                        <th class="num">Qty</th>
                        <th class="num">Price</th>
                        <th class="num">Brokerage Fee</th>
                        <th class="num">Net Cash Effect</th>
                        <th class="num">Realized P&amp;L</th>
                    </tr>
                    </thead>
                    <tbody>
                    <c:choose>
                        <c:when test="${empty trades}">
                            <tr>
                                <td colspan="9" class="muted" style="text-align:center; padding: 20px;">No executed trades recorded yet.</td>
                            </tr>
                        </c:when>
                        <c:otherwise>
                            <c:forEach var="t" items="${trades}">
                                <tr>
                                    <td class="mono muted">#<c:out value="${t.tradeId()}"/></td>
                                    <td class="mono muted"><c:out value="${t.simDate()}"/></td>
                                    <td class="mono" style="font-weight:700;"><c:out value="${t.symbol()}"/></td>
                                    <td class="${t.side() eq 'BUY' ? 'pos' : 'neg'}" style="font-weight:600;"><c:out value="${t.side()}"/></td>
                                    <td class="num"><fmt:formatNumber value="${t.quantity()}" type="number" maxFractionDigits="0"/></td>
                                    <td class="num">&#8377;<fmt:formatNumber value="${t.price()}" type="number" minFractionDigits="2" maxFractionDigits="2"/></td>
                                    <td class="num muted">&#8377;<fmt:formatNumber value="${t.feeAmount()}" type="number" minFractionDigits="2" maxFractionDigits="2"/></td>
                                    <td class="num ${t.netCashEffect() >= 0 ? 'pos' : 'neg'}">
                                        <c:if test="${t.netCashEffect() >= 0}">+</c:if>&#8377;<fmt:formatNumber value="${t.netCashEffect()}" type="number" minFractionDigits="2" maxFractionDigits="2"/>
                                    </td>
                                    <td class="num ${t.realizedPnl() >= 0 ? 'pos' : 'neg'}">
                                        <c:if test="${t.realizedPnl() >= 0}">+</c:if>&#8377;<fmt:formatNumber value="${t.realizedPnl()}" type="number" minFractionDigits="2" maxFractionDigits="2"/>
                                    </td>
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

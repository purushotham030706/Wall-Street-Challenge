<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Authenticated Session | Wall Street Challenge</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/wsc-terminal.css">
</head>
<body>
<div class="terminal-banner">
    <span>WALL STREET CHALLENGE // PROTECTED SESSION</span>
    <span class="terminal-badge">AUTHENTICATED</span>
</div>

<main class="auth-shell">
    <section class="terminal-card">
        <div class="brand-row">
            <div class="brand-mark">W</div>
            <h1 class="brand-title">Session Active</h1>
        </div>
        <p class="subtitle">Authentication verified via HttpSession with CSRF and session rotation active.</p>

        <div class="kv-row">
            <span class="kv-label">Username</span>
            <span class="kv-value"><c:out value="${authUser.username}"/></span>
        </div>
        <div class="kv-row" style="margin-bottom: 20px;">
            <span class="kv-label">Role</span>
            <span class="kv-value"><c:out value="${authUser.roleCode}"/></span>
        </div>

        <form action="${pageContext.request.contextPath}/logout" method="post">
            <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}'/>">
            <button type="submit" class="btn-danger" style="width: 100%;">Sign Out</button>
        </form>
    </section>
</main>
</body>
</html>

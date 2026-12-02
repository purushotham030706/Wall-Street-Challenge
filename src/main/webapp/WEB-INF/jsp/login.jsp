<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Sign In | Wall Street Challenge</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/wsc-terminal.css">
</head>
<body>
<div class="terminal-banner">
    <span>WALL STREET CHALLENGE // MARKET SIMULATION TERMINAL</span>
    <span class="terminal-badge">AUTH GATEWAY</span>
</div>

<main class="auth-shell">
    <section class="terminal-card">
        <div class="brand-row">
            <div class="brand-mark">W</div>
            <h1 class="brand-title">Terminal Sign In</h1>
        </div>
        <p class="subtitle">Authenticate with your username or email to access the simulation environment.</p>

        <c:if test="${not empty successMessage}">
            <div class="alert alert-success"><c:out value="${successMessage}"/></div>
        </c:if>
        <c:if test="${not empty errorMessage}">
            <div class="alert alert-error"><c:out value="${errorMessage}"/></div>
        </c:if>

        <form action="${pageContext.request.contextPath}/login" method="post" autocomplete="off">
            <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}'/>">

            <div class="form-field">
                <label for="identifier">Username or Email</label>
                <input type="text"
                       id="identifier"
                       name="identifier"
                       maxlength="254"
                       required
                       autofocus
                       value="<c:out value='${identifierValue}'/>"
                       placeholder="trader_one or trader@example.com">
            </div>

            <div class="form-field">
                <label for="password">Password</label>
                <input type="password"
                       id="password"
                       name="password"
                       maxlength="72"
                       required
                       placeholder="Enter password">
            </div>

            <button type="submit" class="btn-primary">Sign In</button>
        </form>

        <div class="auth-footer">
            New trader? <a href="${pageContext.request.contextPath}/register">Create an account</a>
        </div>
    </section>
</main>
</body>
</html>

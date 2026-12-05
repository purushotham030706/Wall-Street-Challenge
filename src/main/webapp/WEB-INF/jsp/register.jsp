<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Register | Wall Street Challenge</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/wsc-terminal.css">
</head>
<body>
<div class="terminal-banner">
    <span>WALL STREET CHALLENGE // MARKET SIMULATION TERMINAL</span>
    <span class="terminal-badge">PLAYER ONBOARDING</span>
</div>

<main class="auth-shell">
    <section class="terminal-card">
        <div class="brand-row">
            <div class="brand-mark">W</div>
            <h1 class="brand-title">Create Trader Account</h1>
        </div>
        <p class="subtitle">Register a new PLAYER profile for the Wall Street Challenge simulator.</p>

        <c:if test="${not empty errorMessage}">
            <div class="alert alert-error"><c:out value="${errorMessage}"/></div>
        </c:if>

        <form action="${pageContext.request.contextPath}/register" method="post" autocomplete="off">
            <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}'/>">

            <div class="form-field">
                <label for="username">Username</label>
                <input type="text"
                       id="username"
                       name="username"
                       minlength="3"
                       maxlength="30"
                       required
                       autofocus
                       value="<c:out value='${usernameValue}'/>"
                       placeholder="3-30 chars (letters, digits, . _ -)">
            </div>

            <div class="form-field">
                <label for="email">Email Address</label>
                <input type="email"
                       id="email"
                       name="email"
                       maxlength="254"
                       required
                       value="<c:out value='${emailValue}'/>"
                       placeholder="trader@example.com">
            </div>

            <div class="form-field">
                <label for="password">Password</label>
                <input type="password"
                       id="password"
                       name="password"
                       minlength="8"
                       maxlength="72"
                       required
                       placeholder="8-72 UTF-8 bytes">
                <span class="hint">Minimum 8 characters (max 72 UTF-8 bytes for BCrypt).</span>
            </div>

            <div class="form-field">
                <label for="confirmPassword">Confirm Password</label>
                <input type="password"
                       id="confirmPassword"
                       name="confirmPassword"
                       minlength="8"
                       maxlength="72"
                       required
                       placeholder="Re-enter password">
            </div>

            <button type="submit" class="btn-primary">Create Account</button>
        </form>

        <div class="auth-footer">
            Already registered? <a href="${pageContext.request.contextPath}/login">Sign in</a>
        </div>
    </section>
</main>
</body>
</html>

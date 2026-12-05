package com.wsc.web;

import com.wsc.auth.AuthService;
import com.wsc.auth.AuthenticatedUser;
import com.wsc.auth.AuthenticationException;
import com.wsc.auth.UserAccount;
import com.wsc.auth.UserAuthDao;
import com.wsc.common.tx.TransactionManager;
import com.wsc.security.CsrfTokenManager;
import com.wsc.security.PasswordHasher;
import com.wsc.security.SessionSecurity;
import org.junit.jupiter.api.Test;

import javax.servlet.FilterChain;
import javax.servlet.RequestDispatcher;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import javax.sql.DataSource;
import java.io.IOException;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuthSecurityWebTest {

    @Test
    void csrfFilterRejectsMissingOrInvalidTokensAndAcceptsValidTokens() throws IOException, ServletException {
        CsrfFilter filter = new CsrfFilter();

        // Missing session -> 403
        TestHttpExchange noSession = new TestHttpExchange("POST", "/wsc", "/wsc/login", false);
        AtomicBoolean chainCalled = new AtomicBoolean(false);
        filter.doFilter(noSession.request(), noSession.response(), (req, resp) -> chainCalled.set(true));
        assertEquals(HttpServletResponse.SC_FORBIDDEN, noSession.status);
        assertFalse(chainCalled.get());

        // Mismatched token -> 403
        TestHttpExchange badToken = new TestHttpExchange("POST", "/wsc", "/wsc/login", false);
        HttpSession session = badToken.request().getSession(true);
        String validToken = CsrfTokenManager.getOrCreateToken(session);
        badToken.params.put(CsrfTokenManager.FORM_PARAM, "wrong-token");
        filter.doFilter(badToken.request(), badToken.response(), (req, resp) -> chainCalled.set(true));
        assertEquals(HttpServletResponse.SC_FORBIDDEN, badToken.status);
        assertFalse(chainCalled.get());

        // Matching form token -> allowed
        TestHttpExchange goodForm = new TestHttpExchange("POST", "/wsc", "/wsc/login", false);
        goodForm.session = badToken.session;
        goodForm.params.put(CsrfTokenManager.FORM_PARAM, validToken);
        filter.doFilter(goodForm.request(), goodForm.response(), (req, resp) -> chainCalled.set(true));
        assertTrue(chainCalled.get());

        // Matching header token -> allowed
        TestHttpExchange goodHeader = new TestHttpExchange("POST", "/wsc", "/wsc/logout", false);
        goodHeader.session = badToken.session;
        goodHeader.requestHeaders.put(CsrfTokenManager.HEADER_NAME, validToken);
        AtomicBoolean headerChainCalled = new AtomicBoolean(false);
        filter.doFilter(goodHeader.request(), goodHeader.response(), (req, resp) -> headerChainCalled.set(true));
        assertTrue(headerChainCalled.get());
    }

    @Test
    void authFilterProtectsAppRoutesAndRedirectsAuthenticatedUsersAwayFromGuestRoutes()
            throws IOException, ServletException {
        AuthFilter filter = new AuthFilter();

        // Unauthenticated /app/home -> redirect /login
        TestHttpExchange anonApp = new TestHttpExchange("GET", "/wsc", "/wsc/app/home", false);
        AtomicBoolean called = new AtomicBoolean(false);
        filter.doFilter(anonApp.request(), anonApp.response(), (req, resp) -> called.set(true));
        assertFalse(called.get());
        assertEquals("/wsc/login", anonApp.redirectTarget);

        // Unauthenticated /login -> allowed
        TestHttpExchange anonLogin = new TestHttpExchange("GET", "/wsc", "/wsc/login", false);
        filter.doFilter(anonLogin.request(), anonLogin.response(), (req, resp) -> called.set(true));
        assertTrue(called.get());

        // Authenticated /login and /register -> redirect /app/home
        TestHttpExchange authedLogin = new TestHttpExchange("GET", "/wsc", "/wsc/login", false);
        authedLogin.request().getSession(true).setAttribute(
                SessionSecurity.AUTH_USER_ATTR, new AuthenticatedUser(1L, "alice", "PLAYER"));
        AtomicBoolean authedChain = new AtomicBoolean(false);
        filter.doFilter(authedLogin.request(), authedLogin.response(), (req, resp) -> authedChain.set(true));
        assertFalse(authedChain.get());
        assertEquals("/wsc/app/home", authedLogin.redirectTarget);

        TestHttpExchange authedRegister = new TestHttpExchange("GET", "/wsc", "/wsc/register", false);
        authedRegister.session = authedLogin.session;
        filter.doFilter(authedRegister.request(), authedRegister.response(), (req, resp) -> authedChain.set(true));
        assertFalse(authedChain.get());
        assertEquals("/wsc/app/home", authedRegister.redirectTarget);
    }

    @Test
    void loginRotatesSessionIdWipesPreLoginStateAndLogoutRequiresPost() throws Exception {
        AuthService authService = singleUserAuthService("alice", "alice@example.com", "StrongPass#1");
        LoginServlet loginServlet = new LoginServlet(authService);
        LogoutServlet logoutServlet = new LogoutServlet(authService);

        // Pre-login session with planted attribute (simulating session fixation setup)
        TestHttpExchange loginExchange = new TestHttpExchange("POST", "/wsc", "/wsc/login", false);
        HttpSession preAuthSession = loginExchange.request().getSession(true);
        String oldSessionId = preAuthSession.getId();
        String oldCsrf = CsrfTokenManager.getOrCreateToken(preAuthSession);
        preAuthSession.setAttribute("planted", "attacker-value");

        loginExchange.params.put("identifier", "alice");
        loginExchange.params.put("password", "StrongPass#1");

        loginServlet.doPost(loginExchange.request(), loginExchange.response());

        assertEquals("/wsc/app/home", loginExchange.redirectTarget);
        assertTrue(loginExchange.invalidatedSessions.contains(oldSessionId));
        HttpSession postAuthSession = loginExchange.session;
        assertNotNull(postAuthSession);
        assertNotEquals(oldSessionId, postAuthSession.getId());
        assertNull(postAuthSession.getAttribute("planted"));
        assertNotEquals(oldCsrf, postAuthSession.getAttribute(CsrfTokenManager.SESSION_ATTR));

        AuthenticatedUser sessionUser = (AuthenticatedUser) postAuthSession.getAttribute(SessionSecurity.AUTH_USER_ATTR);
        assertNotNull(sessionUser);
        assertEquals("alice", sessionUser.username());
        assertEquals("PLAYER", sessionUser.roleCode());

        // Failed login preserves identifier, sets 401 generic error, leaves user unauthenticated
        TestHttpExchange badLogin = new TestHttpExchange("POST", "/wsc", "/wsc/login", false);
        badLogin.params.put("identifier", "alice");
        badLogin.params.put("password", "WrongPass#99");
        loginServlet.doPost(badLogin.request(), badLogin.response());
        assertEquals(HttpServletResponse.SC_UNAUTHORIZED, badLogin.status);
        assertEquals(AuthService.GENERIC_LOGIN_ERROR, badLogin.requestAttrs.get("errorMessage"));
        assertEquals("/WEB-INF/jsp/login.jsp", badLogin.forwardedPath);
        assertNull(SessionSecurity.getAuthenticatedUser(badLogin.request()));

        // GET /logout -> 405 Method Not Allowed, session stays intact
        TestHttpExchange getLogout = new TestHttpExchange("GET", "/wsc", "/wsc/logout", false);
        getLogout.session = postAuthSession;
        logoutServlet.doGet(getLogout.request(), getLogout.response());
        assertEquals(HttpServletResponse.SC_METHOD_NOT_ALLOWED, getLogout.status);
        assertNotNull(getLogout.session);

        // POST /logout -> invalidates session and redirects to /login?loggedOut=1
        TestHttpExchange postLogout = new TestHttpExchange("POST", "/wsc", "/wsc/logout", false);
        postLogout.session = postAuthSession;
        String authedSessionId = postAuthSession.getId();
        logoutServlet.doPost(postLogout.request(), postLogout.response());
        assertTrue(loginExchange.invalidatedSessions.contains(authedSessionId));
        assertNull(postAuthSession.getAttribute(SessionSecurity.AUTH_USER_ATTR));
        assertNull(SessionSecurity.getAuthenticatedUser(postLogout.request()));
        assertEquals("/wsc/login?loggedOut=1", postLogout.redirectTarget);
    }

    @Test
    void registerServletHandlesSuccessValidationAndDuplicateErrors() throws Exception {
        AuthService authService = singleUserAuthService("existing_user", "existing@example.com", "StrongPass#1");
        RegisterServlet registerServlet = new RegisterServlet(authService);

        // Validation error -> 400 and preserves safe fields only
        TestHttpExchange badInput = new TestHttpExchange("POST", "/wsc", "/wsc/register", false);
        badInput.params.put("username", "new_user");
        badInput.params.put("email", "new@example.com");
        badInput.params.put("password", "short");
        badInput.params.put("confirmPassword", "short");
        registerServlet.doPost(badInput.request(), badInput.response());
        assertEquals(HttpServletResponse.SC_BAD_REQUEST, badInput.status);
        assertEquals("new_user", badInput.requestAttrs.get("usernameValue"));
        assertEquals("new@example.com", badInput.requestAttrs.get("emailValue"));
        assertNotNull(badInput.requestAttrs.get("errorMessage"));
        assertNotNull(badInput.requestAttrs.get(CsrfTokenManager.REQUEST_ATTR));
        assertEquals("/WEB-INF/jsp/register.jsp", badInput.forwardedPath);

        // Duplicate user -> 409 Conflict
        TestHttpExchange dupUser = new TestHttpExchange("POST", "/wsc", "/wsc/register", false);
        dupUser.params.put("username", "existing_user");
        dupUser.params.put("email", "other@example.com");
        dupUser.params.put("password", "StrongPass#1");
        dupUser.params.put("confirmPassword", "StrongPass#1");
        registerServlet.doPost(dupUser.request(), dupUser.response());
        assertEquals(HttpServletResponse.SC_CONFLICT, dupUser.status);
        assertEquals("/WEB-INF/jsp/register.jsp", dupUser.forwardedPath);

        // Successful registration -> flash + redirect to /login
        TestHttpExchange okReg = new TestHttpExchange("POST", "/wsc", "/wsc/register", false);
        okReg.params.put("username", "fresh_trader");
        okReg.params.put("email", "fresh@example.com");
        okReg.params.put("password", "StrongPass#1");
        okReg.params.put("confirmPassword", "StrongPass#1");
        registerServlet.doPost(okReg.request(), okReg.response());
        assertEquals("/wsc/login", okReg.redirectTarget);
        assertNotNull(SessionSecurity.consumeFlashSuccess(okReg.request()));
    }

    @Test
    void securityHeadersFilterSetsHeadersAndEnforcesSecureCookiesOverHttps() throws IOException, ServletException {
        SecurityHeadersFilter filter = new SecurityHeadersFilter();

        TestHttpExchange httpsExchange = new TestHttpExchange("GET", "/wsc", "/wsc/login", true);
        filter.doFilter(httpsExchange.request(), httpsExchange.response(), (req, resp) ->
                ((HttpServletResponse) resp).addHeader("Set-Cookie", "JSESSIONID=abc123; Path=/wsc"));

        assertEquals("nosniff", httpsExchange.responseHeaders.get("X-Content-Type-Options"));
        assertEquals("DENY", httpsExchange.responseHeaders.get("X-Frame-Options"));
        assertEquals("no-store, no-cache, must-revalidate", httpsExchange.responseHeaders.get("Cache-Control"));
        String setCookie = httpsExchange.responseHeaders.get("Set-Cookie");
        assertTrue(setCookie.contains("HttpOnly"));
        assertTrue(setCookie.contains("Secure"));
        assertTrue(setCookie.contains("SameSite=Lax"));

        String plainHttpCookie = SecurityHeadersFilter.hardenSetCookieHeader("JSESSIONID=abc123; Path=/wsc", false);
        assertTrue(plainHttpCookie.contains("HttpOnly"));
        assertTrue(plainHttpCookie.contains("SameSite=Lax"));
        assertFalse(plainHttpCookie.contains("Secure"));
    }

    private static AuthService singleUserAuthService(String username, String email, String rawPassword) {
        String hash = PasswordHasher.hash(rawPassword);
        UserAccount account = new UserAccount(10L, username, email, hash, "PLAYER", "ACTIVE", Instant.now());

        Connection conn = (Connection) Proxy.newProxyInstance(
                AuthSecurityWebTest.class.getClassLoader(),
                new Class<?>[]{Connection.class},
                (p, m, a) -> switch (m.getName()) {
                    case "getAutoCommit" -> false;
                    case "setAutoCommit", "commit", "rollback", "close" -> null;
                    default -> throw new UnsupportedOperationException(m.getName());
                });
        DataSource ds = (DataSource) Proxy.newProxyInstance(
                AuthSecurityWebTest.class.getClassLoader(),
                new Class<?>[]{DataSource.class},
                (p, m, a) -> "getConnection".equals(m.getName()) ? conn : null);

        UserAuthDao dao = new UserAuthDao() {
            @Override
            public boolean existsByUsername(Connection c, String u) {
                return username.equalsIgnoreCase(u);
            }

            @Override
            public boolean existsByEmail(Connection c, String e) {
                return email.equalsIgnoreCase(e);
            }

            @Override
            public int resolveRoleId(Connection c, String roleCode) {
                return 1;
            }

            @Override
            public long insertUser(Connection c, String u, String e, String pwHash, int roleId) {
                return 11L;
            }

            @Override
            public void insertInvestorProfile(Connection c, long userId, String displayName) {
            }

            @Override
            public void insertUserPreference(Connection c, long userId) {
            }

            @Override
            public Optional<UserAccount> findByUsernameOrEmail(Connection c, String id) {
                if (username.equalsIgnoreCase(id) || email.equalsIgnoreCase(id)) {
                    return Optional.of(account);
                }
                return Optional.empty();
            }

            @Override
            public void updateLastLogin(Connection c, long userId) {
            }

            @Override
            public void insertLoginAttempt(Connection c, String identifier, String ipAddress, boolean success) {
            }

            @Override
            public void insertAuditLog(Connection c, Long userId, String action, String entityType, String entityId, String detail, String ip) {
            }
        };
        return new AuthService(new TransactionManager(ds), dao);
    }

    private static final class TestHttpExchange {
        final String method;
        final String contextPath;
        final String requestUri;
        final boolean secure;
        final Map<String, String> params = new HashMap<>();
        final Map<String, Object> requestAttrs = new HashMap<>();
        final Map<String, String> requestHeaders = new HashMap<>();
        final Map<String, String> responseHeaders = new HashMap<>();
        final List<String> invalidatedSessions = new ArrayList<>();
        final AtomicInteger sessionSeq = new AtomicInteger(1);

        HttpSession session;
        int status = HttpServletResponse.SC_OK;
        String redirectTarget;
        String forwardedPath;

        TestHttpExchange(String method, String contextPath, String requestUri, boolean secure) {
            this.method = method;
            this.contextPath = contextPath;
            this.requestUri = requestUri;
            this.secure = secure;
        }

        HttpServletRequest request() {
            return (HttpServletRequest) Proxy.newProxyInstance(
                    AuthSecurityWebTest.class.getClassLoader(),
                    new Class<?>[]{HttpServletRequest.class},
                    (proxy, m, args) -> switch (m.getName()) {
                        case "getMethod" -> method;
                        case "getContextPath" -> contextPath;
                        case "getRequestURI" -> requestUri;
                        case "isSecure" -> secure;
                        case "getRemoteAddr" -> "127.0.0.1";
                        case "getParameter" -> params.get((String) args[0]);
                        case "getHeader" -> requestHeaders.get((String) args[0]);
                        case "getAttribute" -> requestAttrs.get((String) args[0]);
                        case "setAttribute" -> {
                            requestAttrs.put((String) args[0], args[1]);
                            yield null;
                        }
                        case "getSession" -> {
                            boolean create = args == null || args.length == 0 || Boolean.TRUE.equals(args[0]);
                            if (session == null && create) {
                                session = createSession("sess-" + sessionSeq.getAndIncrement());
                            }
                            yield session;
                        }
                        case "getRequestDispatcher" -> {
                            String target = (String) args[0];
                            yield (RequestDispatcher) Proxy.newProxyInstance(
                                    AuthSecurityWebTest.class.getClassLoader(),
                                    new Class<?>[]{RequestDispatcher.class},
                                    (dp, dm, da) -> {
                                        if ("forward".equals(dm.getName())) {
                                            forwardedPath = target;
                                            return null;
                                        }
                                        throw new UnsupportedOperationException(dm.getName());
                                    });
                        }
                        default -> throw new UnsupportedOperationException("Unexpected HttpServletRequest method: " + m.getName());
                    });
        }

        HttpServletResponse response() {
            return (HttpServletResponse) Proxy.newProxyInstance(
                    AuthSecurityWebTest.class.getClassLoader(),
                    new Class<?>[]{HttpServletResponse.class},
                    (proxy, m, args) -> switch (m.getName()) {
                        case "setStatus" -> {
                            status = (Integer) args[0];
                            yield null;
                        }
                        case "sendError" -> {
                            status = (Integer) args[0];
                            yield null;
                        }
                        case "sendRedirect" -> {
                            status = HttpServletResponse.SC_FOUND;
                            redirectTarget = (String) args[0];
                            yield null;
                        }
                        case "setHeader", "addHeader" -> {
                            responseHeaders.put((String) args[0], (String) args[1]);
                            yield null;
                        }
                        default -> throw new UnsupportedOperationException("Unexpected HttpServletResponse method: " + m.getName());
                    });
        }

        private HttpSession createSession(String id) {
            Map<String, Object> attrs = new HashMap<>();
            AtomicReference<HttpSession> ref = new AtomicReference<>();
            HttpSession s = (HttpSession) Proxy.newProxyInstance(
                    AuthSecurityWebTest.class.getClassLoader(),
                    new Class<?>[]{HttpSession.class},
                    (proxy, m, args) -> switch (m.getName()) {
                        case "getId" -> id;
                        case "getAttribute" -> attrs.get((String) args[0]);
                        case "setAttribute" -> {
                            attrs.put((String) args[0], args[1]);
                            yield null;
                        }
                        case "removeAttribute" -> {
                            attrs.remove((String) args[0]);
                            yield null;
                        }
                        case "getAttributeNames" -> Collections.enumeration(attrs.keySet());
                        case "invalidate" -> {
                            attrs.clear();
                            invalidatedSessions.add(id);
                            if (session == ref.get()) {
                                session = null;
                            }
                            yield null;
                        }
                        default -> throw new UnsupportedOperationException("Unexpected HttpSession method: " + m.getName());
                    });
            ref.set(s);
            return s;
        }
    }
}

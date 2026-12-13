package br.com.diegocosta.openbudget.common.ratelimit;

import br.com.diegocosta.openbudget.auth.model.User;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class RateLimitFilterTest {

    private RateLimitFilter filter;

    @BeforeEach
    void setUp() {
        RateLimitProperties properties = new RateLimitProperties();
        properties.setEnabled(true);
        properties.setSignup(new RateLimitProperties.Rule(2, 3600));
        properties.setLogin(new RateLimitProperties.Rule(2, 900));
        properties.setTokenRefresh(new RateLimitProperties.Rule(1, 900));
        properties.setPasswordReset(new RateLimitProperties.Rule(1, 900));
        properties.setPasswordResetVerify(new RateLimitProperties.Rule(2, 900));
        properties.setEmailVerificationSend(new RateLimitProperties.Rule(1, 900));
        properties.setEmailVerificationVerify(new RateLimitProperties.Rule(2, 900));
        properties.setDefaultApi(new RateLimitProperties.Rule(2, 60));

        RateLimitService service = new RateLimitService(properties);
        filter = new RateLimitFilter(properties, service);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("Should block signup endpoint with 429 and Retry-After after exceeding IP limit")
    void shouldRateLimitSignupByIp() throws Exception {
        FilterChain chain = mock(FilterChain.class);

        for (int i = 0; i < 2; i++) {
            MockHttpServletRequest req = new MockHttpServletRequest("POST", "/users/");
            req.setServletPath("/users/");
            req.setRemoteAddr("203.0.113.10");
            MockHttpServletResponse res = new MockHttpServletResponse();

            filter.doFilter(req, res, chain);
            assertEquals(200, res.getStatus());
        }

        MockHttpServletRequest blockedReq = new MockHttpServletRequest("POST", "/users/");
        blockedReq.setServletPath("/users/");
        blockedReq.setRemoteAddr("203.0.113.10");
        MockHttpServletResponse blockedRes = new MockHttpServletResponse();

        filter.doFilter(blockedReq, blockedRes, chain);

        assertEquals(429, blockedRes.getStatus());
        assertNotNull(blockedRes.getHeader(HttpHeaders.RETRY_AFTER));
        assertEquals("0", blockedRes.getHeader("X-Rate-Limit-Remaining"));
        assertTrue(blockedRes.getContentAsString().contains("\"status\":429"));
        verify(chain, times(2)).doFilter(any(), any());
    }

    @Test
    @DisplayName("Should isolate authenticated API rate limit buckets per user even from the same IP")
    void shouldIsolateAuthenticatedApiLimitByUser() throws Exception {
        FilterChain chain = mock(FilterChain.class);

        User userA = new User();
        userA.setId(UUID.randomUUID());
        User userB = new User();
        userB.setId(UUID.randomUUID());

        // Exhaust userA's 2 requests from shared IP
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(userA, null, List.of())
        );
        for (int i = 0; i < 2; i++) {
            MockHttpServletRequest req = new MockHttpServletRequest("GET", "/transaction/");
            req.setServletPath("/transaction/");
            req.setRemoteAddr("198.51.100.5");
            MockHttpServletResponse res = new MockHttpServletResponse();
            filter.doFilter(req, res, chain);
            assertEquals(200, res.getStatus());
        }

        // userA's 3rd request is blocked
        MockHttpServletRequest blockedA = new MockHttpServletRequest("GET", "/transaction/");
        blockedA.setServletPath("/transaction/");
        blockedA.setRemoteAddr("198.51.100.5");
        MockHttpServletResponse resA = new MockHttpServletResponse();
        filter.doFilter(blockedA, resA, chain);
        assertEquals(429, resA.getStatus());

        // userB from the SAME IP is still allowed
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(userB, null, List.of())
        );
        MockHttpServletRequest allowedB = new MockHttpServletRequest("GET", "/transaction/");
        allowedB.setServletPath("/transaction/");
        allowedB.setRemoteAddr("198.51.100.5");
        MockHttpServletResponse resB = new MockHttpServletResponse();
        filter.doFilter(allowedB, resB, chain);
        assertEquals(200, resB.getStatus());
    }

    @Test
    @DisplayName("Should skip rate limiting for /health/ and OPTIONS requests")
    void shouldSkipHealthAndOptions() throws Exception {
        FilterChain chain = mock(FilterChain.class);

        for (int i = 0; i < 5; i++) {
            MockHttpServletRequest healthReq = new MockHttpServletRequest("GET", "/health/");
            healthReq.setServletPath("/health/");
            healthReq.setRemoteAddr("203.0.113.99");
            MockHttpServletResponse healthRes = new MockHttpServletResponse();
            filter.doFilter(healthReq, healthRes, chain);
            assertEquals(200, healthRes.getStatus());
        }

        MockHttpServletRequest optionsReq = new MockHttpServletRequest("OPTIONS", "/auth/");
        optionsReq.setServletPath("/auth/");
        optionsReq.setRemoteAddr("203.0.113.99");
        MockHttpServletResponse optionsRes = new MockHttpServletResponse();
        filter.doFilter(optionsReq, optionsRes, chain);
        assertEquals(200, optionsRes.getStatus());

        verify(chain, times(6)).doFilter(any(), any());
    }

    @Test
    @DisplayName("Should use separate rate limit buckets for forgot-password vs verify-reset-code")
    void shouldSeparateForgotPasswordAndVerifyResetBuckets() throws Exception {
        FilterChain chain = mock(FilterChain.class);

        // 1st forgot-password succeeds (limit = 1)
        MockHttpServletRequest forgot1 = new MockHttpServletRequest("POST", "/auth/forgot-password/");
        forgot1.setServletPath("/auth/forgot-password/");
        forgot1.setRemoteAddr("203.0.113.50");
        MockHttpServletResponse forgotRes1 = new MockHttpServletResponse();
        filter.doFilter(forgot1, forgotRes1, chain);
        assertEquals(200, forgotRes1.getStatus());

        // 2nd forgot-password is blocked
        MockHttpServletRequest forgot2 = new MockHttpServletRequest("POST", "/auth/forgot-password/");
        forgot2.setServletPath("/auth/forgot-password/");
        forgot2.setRemoteAddr("203.0.113.50");
        MockHttpServletResponse forgotRes2 = new MockHttpServletResponse();
        filter.doFilter(forgot2, forgotRes2, chain);
        assertEquals(429, forgotRes2.getStatus());

        // verify-reset-code uses its own bucket (limit = 2) and is still allowed
        MockHttpServletRequest verify1 = new MockHttpServletRequest("POST", "/auth/verify-reset-code/");
        verify1.setServletPath("/auth/verify-reset-code/");
        verify1.setRemoteAddr("203.0.113.50");
        MockHttpServletResponse verifyRes1 = new MockHttpServletResponse();
        filter.doFilter(verify1, verifyRes1, chain);
        assertEquals(200, verifyRes1.getStatus());
    }

    @Test
    @DisplayName("Should use separate rate limit buckets for email-verification resend vs verify")
    void shouldSeparateEmailVerificationResendAndVerifyBuckets() throws Exception {
        FilterChain chain = mock(FilterChain.class);

        MockHttpServletRequest resend1 = new MockHttpServletRequest("POST", "/auth/email-verification/resend/");
        resend1.setServletPath("/auth/email-verification/resend/");
        resend1.setRemoteAddr("203.0.113.60");
        MockHttpServletResponse resendRes1 = new MockHttpServletResponse();
        filter.doFilter(resend1, resendRes1, chain);
        assertEquals(200, resendRes1.getStatus());

        MockHttpServletRequest resend2 = new MockHttpServletRequest("POST", "/auth/email-verification/resend/");
        resend2.setServletPath("/auth/email-verification/resend/");
        resend2.setRemoteAddr("203.0.113.60");
        MockHttpServletResponse resendRes2 = new MockHttpServletResponse();
        filter.doFilter(resend2, resendRes2, chain);
        assertEquals(429, resendRes2.getStatus());

        MockHttpServletRequest verify1 = new MockHttpServletRequest("POST", "/auth/email-verification/verify/");
        verify1.setServletPath("/auth/email-verification/verify/");
        verify1.setRemoteAddr("203.0.113.60");
        MockHttpServletResponse verifyRes1 = new MockHttpServletResponse();
        filter.doFilter(verify1, verifyRes1, chain);
        assertEquals(200, verifyRes1.getStatus());
    }

    @Test
    @DisplayName("Should apply dedicated TOKEN_REFRESH rate limit bucket on POST /auth/refresh/")
    void shouldRateLimitTokenRefreshIndependently() throws Exception {
        FilterChain chain = mock(FilterChain.class);

        MockHttpServletRequest refresh1 = new MockHttpServletRequest("POST", "/auth/refresh/");
        refresh1.setServletPath("/auth/refresh/");
        refresh1.setRemoteAddr("203.0.113.70");
        MockHttpServletResponse refreshRes1 = new MockHttpServletResponse();
        filter.doFilter(refresh1, refreshRes1, chain);
        assertEquals(200, refreshRes1.getStatus());

        MockHttpServletRequest refresh2 = new MockHttpServletRequest("POST", "/auth/refresh/");
        refresh2.setServletPath("/auth/refresh/");
        refresh2.setRemoteAddr("203.0.113.70");
        MockHttpServletResponse refreshRes2 = new MockHttpServletResponse();
        filter.doFilter(refresh2, refreshRes2, chain);
        assertEquals(429, refreshRes2.getStatus());
    }
}

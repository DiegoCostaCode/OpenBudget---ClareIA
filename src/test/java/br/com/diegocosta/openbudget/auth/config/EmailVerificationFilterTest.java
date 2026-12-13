package br.com.diegocosta.openbudget.auth.config;

import br.com.diegocosta.openbudget.auth.model.User;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class EmailVerificationFilterTest {

    private EmailVerificationFilter filter;

    @BeforeEach
    void setUp() {
        filter = new EmailVerificationFilter();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("Should block unverified authenticated user with 403 on protected finance routes")
    void shouldBlockUnverifiedUserOnFinanceRoutes() throws Exception {
        authenticate(false);

        String[] protectedPaths = {
                "/transaction/",
                "/transaction/generateview/",
                "/category/",
                "/recurrence/",
                "/savings/summary/",
                "/savings/history/"
        };

        for (String path : protectedPaths) {
            FilterChain chain = mock(FilterChain.class);
            MockHttpServletRequest request = new MockHttpServletRequest("GET", path);
            request.setServletPath(path);
            MockHttpServletResponse response = new MockHttpServletResponse();

            filter.doFilter(request, response, chain);

            assertEquals(403, response.getStatus(), "Expected 403 for path " + path);
            assertTrue(response.getContentAsString().contains("\"status\":403"));
            assertTrue(response.getContentAsString().contains("Email verification is required"));
            verify(chain, never()).doFilter(any(), any());
        }
    }

    @Test
    @DisplayName("Should allow unverified authenticated user on auth, verification, user and health routes")
    void shouldAllowUnverifiedUserOnAuthAndCheckRoutes() throws Exception {
        authenticate(false);

        String[] allowedPaths = {
                "/auth/",
                "/auth/required-info/",
                "/auth/email-verification/resend/",
                "/auth/email-verification/verify/",
                "/users/savings-target/",
                "/health/"
        };

        for (String path : allowedPaths) {
            FilterChain chain = mock(FilterChain.class);
            MockHttpServletRequest request = new MockHttpServletRequest("GET", path);
            request.setServletPath(path);
            MockHttpServletResponse response = new MockHttpServletResponse();

            filter.doFilter(request, response, chain);

            assertEquals(200, response.getStatus(), "Expected 200 for path " + path);
            verify(chain, times(1)).doFilter(request, response);
        }
    }

    @Test
    @DisplayName("Should allow verified authenticated user on finance routes")
    void shouldAllowVerifiedUserOnFinanceRoutes() throws Exception {
        authenticate(true);
        FilterChain chain = mock(FilterChain.class);

        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/transaction/");
        request.setServletPath("/transaction/");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, chain);

        assertEquals(200, response.getStatus());
        verify(chain, times(1)).doFilter(request, response);
    }

    @Test
    @DisplayName("Should pass through unauthenticated requests and OPTIONS preflight")
    void shouldPassThroughUnauthenticatedAndOptions() throws Exception {
        FilterChain chain = mock(FilterChain.class);

        MockHttpServletRequest unauthReq = new MockHttpServletRequest("GET", "/transaction/");
        unauthReq.setServletPath("/transaction/");
        MockHttpServletResponse unauthRes = new MockHttpServletResponse();
        filter.doFilter(unauthReq, unauthRes, chain);

        authenticate(false);
        MockHttpServletRequest optionsReq = new MockHttpServletRequest("OPTIONS", "/transaction/");
        optionsReq.setServletPath("/transaction/");
        MockHttpServletResponse optionsRes = new MockHttpServletResponse();
        filter.doFilter(optionsReq, optionsRes, chain);

        verify(chain, times(2)).doFilter(any(), any());
    }

    private void authenticate(boolean emailVerified) {
        User user = new User();
        user.setId(UUID.randomUUID());
        user.setEmail("diego@example.com");
        user.setEmailVerified(emailVerified);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null, List.of())
        );
    }
}

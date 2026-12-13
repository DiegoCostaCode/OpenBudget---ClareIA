package br.com.diegocosta.openbudget.auth.service;

import br.com.diegocosta.openbudget.auth.config.JwtTokenProvider;
import br.com.diegocosta.openbudget.auth.dto.login.LoginRequestDTO;
import br.com.diegocosta.openbudget.auth.model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;

import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private AuthenticationManager authenticationManager;

    @Mock
    private JwtTokenProvider jwtTokenProvider;

    @Mock
    private LoginAttemptService loginAttemptService;

    @Mock
    private RefreshTokenService refreshTokenService;

    private AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService(
                authenticationManager,
                jwtTokenProvider,
                loginAttemptService,
                refreshTokenService
        );
    }

    @Test
    @DisplayName("login with rememberMe=false issues session refresh cookie without Max-Age")
    void shouldIssueSessionRefreshCookieWhenRememberMeFalse() {
        User user = new User();
        user.setEmail("diego@example.com");
        Authentication auth = new UsernamePasswordAuthenticationToken(user, null, List.of());

        when(authenticationManager.authenticate(any())).thenReturn(auth);
        when(jwtTokenProvider.generateToken(user)).thenReturn("jwt-access");
        when(refreshTokenService.issue(user, false))
                .thenReturn(new RefreshTokenService.IssuedRefreshToken("raw-refresh", false, 43200));

        AuthService.AuthCookies cookies = authService.login(new LoginRequestDTO("diego@example.com", "Strong123", false));

        assertEquals("acessToken", cookies.accessCookie().getName());
        assertEquals(Duration.ofSeconds(900), cookies.accessCookie().getMaxAge());
        assertTrue(cookies.accessCookie().isHttpOnly());

        assertEquals("refreshToken", cookies.refreshCookie().getName());
        assertTrue(cookies.refreshCookie().isHttpOnly());
        assertTrue(cookies.refreshCookie().getMaxAge().isNegative(), "Session cookie should not set Max-Age");
        assertFalse(cookies.refreshCookie().toString().contains("Max-Age"));
    }

    @Test
    @DisplayName("login with rememberMe=true issues persistent refresh cookie with 14-day Max-Age")
    void shouldIssuePersistentRefreshCookieWhenRememberMeTrue() {
        User user = new User();
        user.setEmail("diego@example.com");
        Authentication auth = new UsernamePasswordAuthenticationToken(user, null, List.of());

        when(authenticationManager.authenticate(any())).thenReturn(auth);
        when(jwtTokenProvider.generateToken(user)).thenReturn("jwt-access");
        when(refreshTokenService.issue(user, true))
                .thenReturn(new RefreshTokenService.IssuedRefreshToken("raw-refresh", true, 1209600));

        AuthService.AuthCookies cookies = authService.login(new LoginRequestDTO("diego@example.com", "Strong123", true));

        assertEquals(Duration.ofSeconds(1209600), cookies.refreshCookie().getMaxAge());
        assertTrue(cookies.refreshCookie().toString().contains("Max-Age=1209600"));
    }

    @Test
    @DisplayName("logout revokes refresh token and returns both cookies with Max-Age=0")
    void shouldRevokeAndClearBothCookiesOnLogout() {
        AuthService.AuthCookies cleared = authService.logout("raw-refresh");

        verify(refreshTokenService).revokeByRawToken("raw-refresh");
        assertEquals(Duration.ZERO, cleared.accessCookie().getMaxAge());
        assertEquals("", cleared.accessCookie().getValue());
        assertEquals(Duration.ZERO, cleared.refreshCookie().getMaxAge());
        assertEquals("", cleared.refreshCookie().getValue());
    }

    @Test
    @DisplayName("refresh rotates token and emits fresh access and refresh cookies")
    void shouldRotateTokensOnRefresh() {
        User user = new User();
        user.setEmail("diego@example.com");

        when(refreshTokenService.rotate("old-refresh"))
                .thenReturn(new RefreshTokenService.RotatedSession(
                        user,
                        new RefreshTokenService.IssuedRefreshToken("new-refresh", true, 1209600)
                ));
        when(jwtTokenProvider.generateToken(user)).thenReturn("new-jwt");

        AuthService.AuthCookies cookies = authService.refresh("old-refresh");

        assertEquals("new-jwt", cookies.accessCookie().getValue());
        assertEquals("new-refresh", cookies.refreshCookie().getValue());
        assertEquals(Duration.ofSeconds(1209600), cookies.refreshCookie().getMaxAge());
    }
}

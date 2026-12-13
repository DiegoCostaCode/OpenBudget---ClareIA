package br.com.diegocosta.openbudget.auth.service;

import br.com.diegocosta.openbudget.auth.config.JwtTokenProvider;
import br.com.diegocosta.openbudget.auth.dto.login.LoginRequestDTO;
import br.com.diegocosta.openbudget.auth.dto.login.LoginResponseDTO;
import br.com.diegocosta.openbudget.auth.model.User;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseCookie;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
@RequiredArgsConstructor
public class AuthService {

    @Value("${api.security.token.acess-token-expiration:900}")
    private Long acessTokenExpiration = 900L;

    private final AuthenticationManager authenticationManager;
    private final JwtTokenProvider jwtTokenProvider;
    private final LoginAttemptService loginAttemptService;
    private final RefreshTokenService refreshTokenService;

    @Value("${app.security.cookie.secure:false}")
    private Boolean cookieSecure = false;

    @Value("${app.security.cookie.same-site:Lax}")
    private String cookieSameSite = "Lax";

    @Value("${app.security.cookie.refresh-path:/}")
    private String refreshCookiePath = "/";

    public record AuthCookies(ResponseCookie accessCookie, ResponseCookie refreshCookie) {
    }

    public User getAutheticatedUser(){
        return getOptionalAuthenticatedUser()
                .orElseThrow(() -> new BadCredentialsException("Authentication required"));
    }

    public Optional<User> getOptionalAuthenticatedUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null || !(authentication.getPrincipal() instanceof User user)) {
            return Optional.empty();
        }

        return Optional.of(user);
    }

    public AuthCookies login(LoginRequestDTO loginRequestDTO){
        loginAttemptService.checkNotLocked(loginRequestDTO.email());

        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(
                            loginRequestDTO.email(),
                            loginRequestDTO.password()
                    )
            );
        } catch (AuthenticationException ex) {
            loginAttemptService.recordFailedAttempt(loginRequestDTO.email());
            throw ex;
        }

        User user = (User) authentication.getPrincipal();
        loginAttemptService.resetAttempts(user);

        String accessToken = jwtTokenProvider.generateToken(user);
        RefreshTokenService.IssuedRefreshToken refreshToken =
                refreshTokenService.issue(user, loginRequestDTO.isRememberMe());

        return new AuthCookies(
                buildAcessCookie(accessToken),
                buildRefreshCookie(refreshToken)
        );
    }

    public AuthCookies refresh(String rawRefreshToken) {
        RefreshTokenService.RotatedSession rotated = refreshTokenService.rotate(rawRefreshToken);
        String newAccessToken = jwtTokenProvider.generateToken(rotated.user());
        return new AuthCookies(
                buildAcessCookie(newAccessToken),
                buildRefreshCookie(rotated.refreshToken())
        );
    }

    public AuthCookies logout(String rawRefreshToken) {
        refreshTokenService.revokeByRawToken(rawRefreshToken);
        return buildClearedCookies();
    }

    public AuthCookies buildClearedCookies() {
        return new AuthCookies(
                buildClearedAccessCookie(),
                buildClearedRefreshCookie()
        );
    }

    public ResponseCookie buildAcessCookie(String token){
        return ResponseCookie.from("acessToken", token)
                .httpOnly(true)
                .secure(cookieSecure)
                .path("/")
                .maxAge(acessTokenExpiration)
                .sameSite(cookieSameSite)
                .build();
    }

    public ResponseCookie buildRefreshCookie(RefreshTokenService.IssuedRefreshToken refreshToken) {
        ResponseCookie.ResponseCookieBuilder builder = ResponseCookie.from("refreshToken", refreshToken.rawToken())
                .httpOnly(true)
                .secure(cookieSecure)
                .path(refreshCookiePath)
                .sameSite(cookieSameSite);

        if (refreshToken.rememberMe()) {
            builder.maxAge(refreshToken.ttlSeconds());
        }

        return builder.build();
    }

    public ResponseCookie buildClearedAccessCookie() {
        return ResponseCookie.from("acessToken", "")
                .httpOnly(true)
                .secure(cookieSecure)
                .path("/")
                .maxAge(0)
                .sameSite(cookieSameSite)
                .build();
    }

    public ResponseCookie buildClearedRefreshCookie() {
        return ResponseCookie.from("refreshToken", "")
                .httpOnly(true)
                .secure(cookieSecure)
                .path(refreshCookiePath)
                .maxAge(0)
                .sameSite(cookieSameSite)
                .build();
    }


}

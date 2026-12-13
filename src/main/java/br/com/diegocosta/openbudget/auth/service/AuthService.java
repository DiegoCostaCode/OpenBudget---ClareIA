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

    @Value("${api.security.token.acess-token-expiration}")
    private Long acessTokenExpiration;

    private final AuthenticationManager authenticationManager;
    private final JwtTokenProvider jwtTokenProvider;
    private final LoginAttemptService loginAttemptService;

    @Value("${app.security.cookie.secure:false}")
    private Boolean cookieSecure;

    @Value("${app.security.cookie.same-site:Lax}")
    private String cookieSameSite;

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

    public ResponseCookie login(LoginRequestDTO loginRequestDTO){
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

        String token = jwtTokenProvider.generateToken(user);

        return buildAcessCookie(token);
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


}

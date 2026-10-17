package br.com.diegocosta.openbudget.service;

import br.com.diegocosta.openbudget.config.JwtTokenProvider;
import br.com.diegocosta.openbudget.dto.login.LoginRequestDTO;
import br.com.diegocosta.openbudget.dto.login.LoginResponseDTO;
import br.com.diegocosta.openbudget.model.User;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseCookie;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuthService {

    @Value("${api.security.token.acess-token-expiration}")
    private Long acessTokenExpiration;

    private final AuthenticationManager authenticationManager;
    private final JwtTokenProvider jwtTokenProvider;

    public User getAutheticatedUser(){
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

        return (User) authentication.getPrincipal();
    }

    public ResponseCookie login(LoginRequestDTO loginRequestDTO){

        try {

            Authentication authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(
                            loginRequestDTO.email(),
                            loginRequestDTO.password()
                    )
            );

            User user = (User) authentication.getPrincipal();

            String token = jwtTokenProvider.generateToken(user);

            return buildAcessCookie(token);

        } catch (BadCredentialsException e) {
            throw new RuntimeException("Invalid username or password");
        }
    }

    public ResponseCookie buildAcessCookie(String token){
        return ResponseCookie.from("acessToken", token)
                .httpOnly(true)
                .secure(false)
                .path("/")
                .maxAge(acessTokenExpiration)
                .sameSite("Lax")
                .build();
    }


}

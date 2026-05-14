package br.com.diegocosta.openbudget.service;

import br.com.diegocosta.openbudget.config.JwtService;
import br.com.diegocosta.openbudget.dto.login.LoginRequestDTO;
import br.com.diegocosta.openbudget.dto.login.LoginResponseDTO;
import br.com.diegocosta.openbudget.model.User;
import lombok.AllArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

@Service
@AllArgsConstructor
public class AuthService {


    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;

    public User getAutheticatedUser(){
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

        return (User) authentication.getPrincipal();
    }

    public LoginResponseDTO login(LoginRequestDTO loginRequestDTO){

        try {

            Authentication authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(
                            loginRequestDTO.email(),
                            loginRequestDTO.password()
                    )
            );

            User user = (User) authentication.getPrincipal();

            String token = jwtService.generateToken(user);

            return new LoginResponseDTO(token);

        } catch (BadCredentialsException e) {

            throw new RuntimeException("Invalid username or password");
        }
    }


}

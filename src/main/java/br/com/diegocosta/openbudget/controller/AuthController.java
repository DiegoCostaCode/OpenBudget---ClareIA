package br.com.diegocosta.openbudget.controller;

import br.com.diegocosta.openbudget.dto.login.LoginRequestDTO;
import br.com.diegocosta.openbudget.dto.login.LoginResponseDTO;
import br.com.diegocosta.openbudget.service.AuthService;
import jakarta.validation.Valid;
import lombok.AllArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/auth/")
@AllArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/")
    public ResponseEntity<LoginResponseDTO> login(@Valid @RequestBody LoginRequestDTO loginRequestDTO){
        LoginResponseDTO loginResponseDTO = authService.login(loginRequestDTO);

        return ResponseEntity.ok(loginResponseDTO);
    }

}

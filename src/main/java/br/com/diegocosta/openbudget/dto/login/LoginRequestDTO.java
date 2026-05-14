package br.com.diegocosta.openbudget.dto.login;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record LoginRequestDTO(
        @Email(message = "Enter a valid e-mail address")
        String email,
        @NotBlank(message = "Password is required")
        @Size(min = 6, message = "Password has at least 6 characters")
        String password
) { }

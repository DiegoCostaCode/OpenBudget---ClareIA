package br.com.diegocosta.openbudget.auth.dto.login;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "User login credentials")
public record LoginRequestDTO(
        @Schema(description = "Registered user email", example = "john.doe@example.com")
        @Email(message = "Enter a valid e-mail address")
        String email,

        @Schema(description = "User account password", example = "StrongPass123")
        @NotBlank(message = "Password is required")
        @Size(min = 6, message = "Password has at least 6 characters")
        String password
) { }

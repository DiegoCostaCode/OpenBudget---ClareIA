package br.com.diegocosta.openbudget.auth.dto.passwordreset;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "Request payload to initiate a password reset and send a 6-digit code by email")
public record ForgotPasswordRequestDTO(

        @Schema(description = "Registered email address of the account", example = "john.doe@example.com")
        @NotBlank(message = "Email is required")
        @Email(message = "Enter a valid e-mail address")
        String email
) {
}

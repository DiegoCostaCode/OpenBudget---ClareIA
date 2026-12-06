package br.com.diegocosta.openbudget.auth.dto.passwordreset;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Standard informational response for password reset steps")
public record PasswordResetMessageResponseDTO(

        @Schema(description = "Human-readable status message", example = "If the email is registered, a verification code has been sent.")
        String message
) {
}

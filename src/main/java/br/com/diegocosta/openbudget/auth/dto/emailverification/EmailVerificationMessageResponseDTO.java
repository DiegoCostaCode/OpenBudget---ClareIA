package br.com.diegocosta.openbudget.auth.dto.emailverification;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Generic response message for email verification operations")
public record EmailVerificationMessageResponseDTO(
        @Schema(description = "Human-readable status message", example = "Email verified successfully.")
        String message
) {
}

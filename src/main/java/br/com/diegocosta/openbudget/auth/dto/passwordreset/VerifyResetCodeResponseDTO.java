package br.com.diegocosta.openbudget.auth.dto.passwordreset;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Response payload returned after successfully verifying the 6-digit reset code")
public record VerifyResetCodeResponseDTO(

        @Schema(description = "Short-lived cryptographic token required to confirm the new password")
        String resetToken,

        @Schema(description = "Token lifetime in seconds", example = "600")
        long expiresInSeconds
) {
}

package br.com.diegocosta.openbudget.auth.dto.emailverification;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;

@Schema(description = "Request payload to resend an email verification code. Email is optional when authenticated and required when unauthenticated.")
public record ResendEmailVerificationRequestDTO(
        @Schema(description = "Account email address (optional when authenticated; required when unauthenticated)", example = "john.doe@example.com")
        @Email(message = "Invalid email format")
        String email
) {
}

package br.com.diegocosta.openbudget.auth.dto.emailverification;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

@Schema(description = "Request payload to confirm an account email using the 6-digit OTP code. Email is optional when authenticated and required when unauthenticated.")
public record VerifyEmailRequestDTO(
        @Schema(description = "Account email address (optional when authenticated; required when unauthenticated)", example = "john.doe@example.com")
        @Email(message = "Invalid email format")
        String email,

        @Schema(description = "6-digit numeric verification code sent by email", example = "482910")
        @NotBlank(message = "Verification code is required")
        @Pattern(regexp = "^\\d{6}$", message = "Verification code must be 6 digits")
        String code
) {
}

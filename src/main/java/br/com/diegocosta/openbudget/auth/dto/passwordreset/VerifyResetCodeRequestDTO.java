package br.com.diegocosta.openbudget.auth.dto.passwordreset;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

@Schema(description = "Request payload to verify the 6-digit password reset code")
public record VerifyResetCodeRequestDTO(

        @Schema(description = "Registered email address of the account", example = "john.doe@example.com")
        @NotBlank(message = "Email is required")
        @Email(message = "Enter a valid e-mail address")
        String email,

        @Schema(description = "6-digit numeric verification code sent by email", example = "482910")
        @NotBlank(message = "Reset code is required")
        @Pattern(regexp = "^\\d{6}$", message = "Reset code must be exactly 6 digits")
        String code
) {
}

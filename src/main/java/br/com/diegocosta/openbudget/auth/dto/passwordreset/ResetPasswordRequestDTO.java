package br.com.diegocosta.openbudget.auth.dto.passwordreset;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@Schema(description = "Request payload to set a new password using a verified reset token")
public record ResetPasswordRequestDTO(

        @Schema(description = "Reset token obtained from POST /auth/verify-reset-code/")
        @NotBlank(message = "Reset token is required")
        String resetToken,

        @Schema(
                description = "New account password. Must be at least 6 characters and contain uppercase, lowercase and numbers",
                example = "NewStrongPass123"
        )
        @NotBlank(message = "New password is required")
        @Size(min = 6, message = "Password must be at least 6 characters")
        @Pattern(
                regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d).+$",
                message = "Password must contain uppercase, lowercase and a number"
        )
        String newPassword
) {
}

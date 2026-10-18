package br.com.diegocosta.openbudget.auth.dto.user;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@Schema(description = "User registration payload")
public record UserRequestDTO(

        @Schema(description = "Full name of the user", example = "John Doe", minLength = 3, maxLength = 50)
        @NotBlank(message = "Your name is required")
        @Size(min = 3, max = 50, message = "Name must have between 3 and 50 caracters")
        String name,

        @Schema(description = "Unique email address for login", example = "john.doe@example.com")
        @Email(message = "Enter a valid e-mail address")
        String email,

        @Schema(
                description = "Account password. Must be at least 6 characters and contain uppercase, lowercase and numbers",
                example = "StrongPass123"
        )
        @NotBlank(message = "Password is required")
        @Size(min = 6, message = "Password must be at least 6 characters")
        @Pattern(
                regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d).+$",
                message = "Password must contain uppercase, lowercase and a number"
        )
        String password
) { }

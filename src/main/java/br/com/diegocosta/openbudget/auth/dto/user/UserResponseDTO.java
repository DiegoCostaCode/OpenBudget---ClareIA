package br.com.diegocosta.openbudget.auth.dto.user;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "User profile public details")
public record UserResponseDTO(
        @Schema(description = "Full name of the user", example = "John Doe")
        String name,

        @Schema(description = "User email address", example = "john.doe@example.com")
        String email
) {
}

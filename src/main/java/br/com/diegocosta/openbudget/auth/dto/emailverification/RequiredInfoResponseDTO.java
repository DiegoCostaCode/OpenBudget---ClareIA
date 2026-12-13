package br.com.diegocosta.openbudget.auth.dto.emailverification;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "Mandatory account information check for the authenticated user")
public record RequiredInfoResponseDTO(
        @Schema(description = "True when all mandatory account requirements are satisfied", example = "false")
        boolean completed,

        @Schema(description = "Whether the user's email address has been verified", example = "false")
        boolean emailVerified,

        @Schema(description = "List of pending mandatory requirements the user must complete", example = "[\"EMAIL_VERIFICATION\"]")
        List<RequiredAccountInfo> pendingRequirements
) {
}

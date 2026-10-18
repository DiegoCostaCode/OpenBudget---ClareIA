package br.com.diegocosta.openbudget.finance.dto.category;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.UUID;

@Schema(description = "Category details")
public record CategoryResponseDTO(
        @Schema(description = "Unique identifier of the category", example = "d9b2d63d-a233-4f1b-87b6-0e1b2c3d4e5f")
        UUID id,

        @Schema(description = "Name of the category", example = "Groceries")
        String name
) {
}

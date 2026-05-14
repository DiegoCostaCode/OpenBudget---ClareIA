package br.com.diegocosta.openbudget.dto.category;

import java.util.UUID;

public record CategoryResponseDTO(
        UUID id,
        String name
) {
}

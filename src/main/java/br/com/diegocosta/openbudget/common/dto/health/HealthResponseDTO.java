package br.com.diegocosta.openbudget.common.dto.health;

import java.time.Instant;

public record HealthResponseDTO(
        String status,
        String database,
        Instant timestamp
) {
}

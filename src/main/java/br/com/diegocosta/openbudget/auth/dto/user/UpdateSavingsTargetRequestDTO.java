package br.com.diegocosta.openbudget.auth.dto.user;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

@Schema(description = "Request payload to update the user savings target percentage")
public record UpdateSavingsTargetRequestDTO(
        @NotNull(message = "Savings target percentage cannot be null")
        @DecimalMin(value = "0.00", message = "Savings target percentage must be at least 0%")
        @DecimalMax(value = "100.00", message = "Savings target percentage cannot exceed 100%")
        @Schema(description = "Desired savings target percentage (e.g. 50.00 for 50%)", example = "50.00")
        BigDecimal savingsTargetPercentage
) {
}

package br.com.diegocosta.openbudget.finance.dto.transaction;

import br.com.diegocosta.openbudget.finance.model.enums.TransactionType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Schema(description = "Partial transaction update payload (PATCH)")
public record TransactionPatchRequestDTO(

        @Schema(description = "Updated transaction amount (must be positive if provided)", example = "175.00", nullable = true)
        @Positive(message = "Amount must be greater than zero")
        BigDecimal amount,

        @Schema(description = "Updated description or title", example = "Supermarket shopping", maxLength = 255, nullable = true)
        @Size(max = 255, message = "Description must have at most 255 characters")
        String description,

        @Schema(description = "Updated transaction type (INCOME or EXPENSE)", example = "EXPENSE", nullable = true)
        TransactionType type,

        @Schema(description = "Updated date of the transaction (YYYY-MM-DD)", example = "2026-11-15", nullable = true)
        LocalDate transactionDate,

        @Schema(description = "Updated category name (blank defaults to 'Outros')", example = "Alimentação", nullable = true)
        String category,

        @Schema(description = "Updated recurrence UUID", example = "c8f1e09c-9c98-4c17-8a4e-1b8f1c2d3e4f", nullable = true)
        UUID recurrence
) {
}

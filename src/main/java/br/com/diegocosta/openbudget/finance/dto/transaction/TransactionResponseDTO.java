package br.com.diegocosta.openbudget.finance.dto.transaction;

import br.com.diegocosta.openbudget.finance.dto.category.CategoryResponseDTO;
import br.com.diegocosta.openbudget.finance.model.enums.TransactionType;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Schema(description = "Transaction details")
public record TransactionResponseDTO(
        @Schema(description = "Unique identifier of the transaction", example = "3fa85f64-5717-4562-b3fc-2c963f66afa6", nullable = true)
        UUID id,

        @Schema(description = "Transaction amount", example = "150.50")
        BigDecimal amount,

        @Schema(description = "Description or memo", example = "Supermarket shopping")
        String description,

        @Schema(description = "Transaction type (INCOME or EXPENSE)", example = "EXPENSE")
        TransactionType type,

        @Schema(description = "Date of the transaction", example = "2026-10-25")
        LocalDate transactionDate,

        @Schema(description = "Category associated with the transaction (defaults to 'Outros')")
        CategoryResponseDTO category,

        @Schema(description = "Parent recurrence UUID when generated from a recurring rule", example = "58a85f64-5717-4562-b3fc-2c963f66afa7", nullable = true)
        UUID recurrenceId,

        @Schema(description = "Recurrence badge tag ('Recorrente' or 'Fatura') when recurring", example = "Recorrente", nullable = true)
        String tag
) {
    public TransactionResponseDTO(
            UUID id,
            BigDecimal amount,
            String description,
            TransactionType type,
            LocalDate transactionDate,
            CategoryResponseDTO category
    ) {
        this(id, amount, description, type, transactionDate, category, null, null);
    }
}

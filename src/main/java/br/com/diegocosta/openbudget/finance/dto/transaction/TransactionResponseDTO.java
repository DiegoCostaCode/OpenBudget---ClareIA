package br.com.diegocosta.openbudget.finance.dto.transaction;

import br.com.diegocosta.openbudget.finance.dto.category.CategoryResponseDTO;
import br.com.diegocosta.openbudget.finance.model.enums.TransactionType;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Schema(description = "Transaction details")
public record TransactionResponseDTO(
    @Schema(description = "Unique identifier of the transaction", example = "3fa85f64-5717-4562-b3fc-2c963f66afa6")
    UUID id,

    @Schema(description = "Transaction amount", example = "150.50")
    BigDecimal amount,

    @Schema(description = "Description or memo", example = "Supermarket shopping")
    String description,

    @Schema(description = "Transaction type (INCOME or EXPENSE)", example = "EXPENSE")
    TransactionType type,

    @Schema(description = "Date of the transaction", example = "2026-10-25")
    LocalDate transactionDate,

    @Schema(description = "Category associated with the transaction", nullable = true)
    CategoryResponseDTO category
) {
}

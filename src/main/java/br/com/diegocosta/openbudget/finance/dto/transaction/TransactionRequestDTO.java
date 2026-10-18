package br.com.diegocosta.openbudget.finance.dto.transaction;

import br.com.diegocosta.openbudget.finance.model.enums.TransactionType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Schema(description = "Transaction creation and update payload")
public record TransactionRequestDTO(

        @Schema(description = "Transaction amount. Must be positive", example = "150.50")
        @NotNull(message = "Amount is required")
        @Positive(message = "Amount must be greater than zero")
        BigDecimal amount,

        @Schema(description = "Brief description or title of the transaction", example = "Supermarket shopping", maxLength = 255)
        @NotBlank(message = "Description is required")
        @Size(max = 255, message = "Description must have at most 255 chracters")
        String description,

        @Schema(description = "Type of transaction", example = "EXPENSE")
        @NotNull(message = "Type is required")
        TransactionType type,

        @Schema(description = "Date when the transaction occurred or is scheduled", example = "2026-10-25")
        @NotNull(message = "Transaction date is required")
        LocalDate transactionDate,

        @Schema(description = "Name of an existing user category to associate with this transaction", example = "Groceries", nullable = true)
        String category,

        @Schema(description = "UUID of the recurrence if generated automatically", example = "c8f1e09c-9c98-4c17-8a4e-1b8f1c2d3e4f", nullable = true)
        UUID recurrence
) { }

package br.com.diegocosta.openbudget.finance.dto.recurrence;

import br.com.diegocosta.openbudget.finance.model.enums.TransactionFrequency;
import br.com.diegocosta.openbudget.finance.model.enums.TransactionType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;

@Schema(description = "Recurrence plan creation payload")
public record RecurrenceRequestDTO(

        @Schema(description = "Amount for each recurring transaction. Must be positive", example = "89.90")
        @NotNull(message = "Amount is required")
        @Positive(message = "Amount must be greater than zero")
        BigDecimal amount,

        @Schema(description = "Description or memo for recurring entries", example = "Internet Fiber Subscription", maxLength = 255)
        @NotBlank(message = "Description is required")
        @Size(max = 255, message = "Description must have at most 255 chracters")
        String description,

        @Schema(description = "Transaction type (INCOME or EXPENSE)", example = "EXPENSE")
        @NotNull(message = "Type is required")
        TransactionType type,

        @Schema(description = "Interval frequency for recurrence", example = "MONTHLY")
        @NotNull(message = "Frequency is required")
        TransactionFrequency frequency,

        @Schema(description = "First occurrence date", example = "2026-11-01")
        @NotNull(message = "Start date is required")
        LocalDate startDate,

        @Schema(description = "Total number of planned occurrences. Leave null or omit for an ongoing/infinite recurrence", example = "12", nullable = true)
        @Min(value = 1, message = "Occurrences must be at least 1")
        Long occurrences,

        @Schema(description = "Name of an existing user category to associate with all generated transactions", example = "Utilities", nullable = true)
        String category
) {

}

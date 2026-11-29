package br.com.diegocosta.openbudget.finance.dto.recurrence;

import br.com.diegocosta.openbudget.finance.model.enums.TransactionFrequency;
import br.com.diegocosta.openbudget.finance.model.enums.TransactionType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;

@Schema(description = "Recurrence plan creation and full update payload")
public record RecurrenceRequestDTO(

        @Schema(description = "Amount for each recurring transaction. Must be positive", example = "89.90")
        @NotNull(message = "Amount is required")
        @Positive(message = "Amount must be greater than zero")
        BigDecimal amount,

        @Schema(description = "Description or memo for recurring entries", example = "Internet Fiber Subscription", maxLength = 255)
        @NotBlank(message = "Description is required")
        @Size(max = 255, message = "Description must have at most 255 characters")
        String description,

        @Schema(description = "Transaction type (INCOME or EXPENSE)", example = "EXPENSE")
        @NotNull(message = "Type is required")
        TransactionType type,

        @Schema(description = "Interval frequency for recurrence (defaults to MONTHLY when omitted)", example = "MONTHLY", nullable = true)
        TransactionFrequency frequency,

        @Schema(description = "First occurrence date (optional when dayOfMonth is provided)", example = "2026-11-01", nullable = true)
        LocalDate startDate,

        @Schema(description = "Total number of planned occurrences. Leave null or omit for an ongoing/infinite recurrence", example = "12", nullable = true)
        @Min(value = 1, message = "Occurrences must be at least 1")
        Long occurrences,

        @Schema(description = "Category name to associate with all generated transactions (defaults to 'Outros')", example = "Serviços", nullable = true)
        String category,

        @Schema(description = "Target day of month (1..31; clamped safely on short months; defaults to startDate day)", example = "5", nullable = true)
        @Min(value = 1, message = "dayOfMonth must be between 1 and 31")
        @Max(value = 31, message = "dayOfMonth must be between 1 and 31")
        Integer dayOfMonth,

        @Schema(description = "Recurrence label ('Recorrente' or 'Fatura'; defaults to 'Recorrente')", example = "Recorrente", nullable = true)
        String tag,

        @Schema(description = "Whether the recurrence is active (defaults to true)", example = "true", nullable = true)
        Boolean active
) {
    public RecurrenceRequestDTO(
            BigDecimal amount,
            String description,
            TransactionType type,
            TransactionFrequency frequency,
            LocalDate startDate,
            Long occurrences,
            String category
    ) {
        this(amount, description, type, frequency, startDate, occurrences, category, null, null, true);
    }
}

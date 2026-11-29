package br.com.diegocosta.openbudget.finance.dto.recurrence;

import br.com.diegocosta.openbudget.finance.model.enums.TransactionFrequency;
import br.com.diegocosta.openbudget.finance.model.enums.TransactionType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

@Schema(description = "Partial recurrence update payload (supports pause/resume via active flag and/or rule edits)")
public record RecurrencePatchRequestDTO(

        @Schema(description = "Updated amount (must be positive if provided)", example = "120.00", nullable = true)
        @Positive(message = "Amount must be greater than zero")
        BigDecimal amount,

        @Schema(description = "Updated description or title", example = "Internet Fiber Subscription", maxLength = 255, nullable = true)
        @Size(max = 255, message = "Description must have at most 255 characters")
        String description,

        @Schema(description = "Updated transaction type (INCOME or EXPENSE)", example = "EXPENSE", nullable = true)
        TransactionType type,

        @Schema(description = "Updated recurrence frequency", example = "MONTHLY", nullable = true)
        TransactionFrequency frequency,

        @Schema(description = "Updated first occurrence date", example = "2026-11-05", nullable = true)
        LocalDate startDate,

        @Schema(description = "Updated total occurrences", example = "12", nullable = true)
        @Min(value = 1, message = "Occurrences must be at least 1")
        Long occurrences,

        @Schema(description = "Updated category name (blank defaults to 'Outros')", example = "Serviços", nullable = true)
        String category,

        @Schema(description = "Updated day of month (1..31)", example = "10", nullable = true)
        @Min(value = 1, message = "dayOfMonth must be between 1 and 31")
        @Max(value = 31, message = "dayOfMonth must be between 1 and 31")
        Integer dayOfMonth,

        @Schema(description = "Updated recurrence tag ('Recorrente' or 'Fatura')", example = "Fatura", nullable = true)
        String tag,

        @Schema(description = "Pause (false) or reactivate (true) the recurrence rule", example = "false", nullable = true)
        Boolean active
) {
}

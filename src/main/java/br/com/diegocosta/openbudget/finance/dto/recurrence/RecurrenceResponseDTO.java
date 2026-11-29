package br.com.diegocosta.openbudget.finance.dto.recurrence;

import br.com.diegocosta.openbudget.finance.dto.category.CategoryResponseDTO;
import br.com.diegocosta.openbudget.finance.dto.transaction.TransactionResponseDTO;
import br.com.diegocosta.openbudget.finance.model.enums.TransactionFrequency;
import br.com.diegocosta.openbudget.finance.model.enums.TransactionType;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Schema(description = "Recurrence plan details including status, tag, day of month, and materialized child transactions")
public record RecurrenceResponseDTO(
        @Schema(description = "Unique identifier of the recurrence plan", example = "58a85f64-5717-4562-b3fc-2c963f66afa7")
        UUID id,

        @Schema(description = "Amount of each occurrence", example = "89.90")
        BigDecimal amount,

        @Schema(description = "Description or title", example = "Internet Fiber Subscription")
        String description,

        @Schema(description = "Transaction type (INCOME or EXPENSE)", example = "EXPENSE")
        TransactionType type,

        @Schema(description = "Frequency of recurrence (DAILY, WEEKLY, MONTHLY, YEARLY)", example = "MONTHLY")
        TransactionFrequency frequency,

        @Schema(description = "Start date of the schedule", example = "2026-11-01")
        LocalDate startDate,

        @Schema(description = "Calculated final occurrence date (null if infinite occurrences)", example = "2027-10-01", nullable = true)
        LocalDate endDate,

        @Schema(description = "Total number of scheduled occurrences (null if continuous)", example = "12", nullable = true)
        Long occurrences,

        @Schema(description = "Associated category (defaults to 'Outros')")
        CategoryResponseDTO category,

        @Schema(description = "Transactions already materialized from this recurrence within the projection window")
        List<TransactionResponseDTO> transactions,

        @Schema(description = "Target day of month (1..31)", example = "5")
        Integer dayOfMonth,

        @Schema(description = "Recurrence tag ('Recorrente' or 'Fatura')", example = "Recorrente")
        String tag,

        @Schema(description = "Whether the recurrence is currently active", example = "true")
        boolean active
) {
}

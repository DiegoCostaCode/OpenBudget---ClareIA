package br.com.diegocosta.openbudget.finance.dto.transaction.projection;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Schema(description = "Upcoming scheduled or recurring expense after today within the analyzed period")
public record UpcomingExpenseDTO(
        @Schema(description = "Transaction UUID when materialized in the database", example = "3fa85f64-5717-4562-b3fc-2c963f66afa6", nullable = true)
        UUID id,

        @Schema(description = "Parent recurrence UUID when generated from a recurring rule", example = "58a85f64-5717-4562-b3fc-2c963f66afa7", nullable = true)
        UUID recurrenceId,

        @Schema(description = "Description of the upcoming expense", example = "Aluguel")
        String description,

        @Schema(description = "Expense amount", example = "2200.00")
        BigDecimal amount,

        @Schema(description = "Scheduled date of the expense", example = "2026-12-05")
        LocalDate date,

        @Schema(description = "Number of days from today until this expense", example = "6")
        long daysUntil,

        @Schema(description = "Category name (defaults to 'Outros')", example = "Moradia")
        String category,

        @Schema(description = "Recurrence badge tag ('Recorrente' or 'Fatura') when recurring", example = "Recorrente", nullable = true)
        String tag
) {
}

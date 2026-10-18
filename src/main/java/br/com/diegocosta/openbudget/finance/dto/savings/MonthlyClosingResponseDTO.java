package br.com.diegocosta.openbudget.finance.dto.savings;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.util.UUID;

@Schema(description = "Details of a finalized monthly closing and savings record")
public record MonthlyClosingResponseDTO(
        @Schema(description = "Unique identifier of the closing record", example = "5a8e1234-5678-4abc-9def-0123456789ab")
        UUID id,

        @Schema(description = "Calendar year of the closing", example = "2026")
        Integer year,

        @Schema(description = "Calendar month of the closing (1 to 12)", example = "9")
        Integer month,

        @Schema(description = "Total income registered in this month", example = "5000.00")
        BigDecimal totalIncome,

        @Schema(description = "Total expenses registered in this month", example = "3850.50")
        BigDecimal totalExpense,

        @Schema(description = "Net savings amount achieved in this month (totalIncome - totalExpense)", example = "1149.50")
        BigDecimal monthlyNetSavings,

        @Schema(description = "Total accumulated savings across all finalized months up to this date", example = "14350.00")
        BigDecimal accumulatedSavings
) {
}

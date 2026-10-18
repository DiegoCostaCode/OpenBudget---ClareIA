package br.com.diegocosta.openbudget.finance.dto.savings;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

@Schema(description = "High-level summary of the user's savings and financial reserve")
public record SavingsSummaryResponseDTO(
        @Schema(description = "Total accumulated savings across all finalized months", example = "14350.00")
        BigDecimal totalAccumulatedSavings,

        @Schema(description = "Net savings achieved in the most recently finalized month", example = "1149.50")
        BigDecimal lastMonthNetSavings,

        @Schema(description = "Year of the last finalized month", example = "2026")
        Integer lastClosedYear,

        @Schema(description = "Month of the last finalized month (1 to 12)", example = "9")
        Integer lastClosedMonth,

        @Schema(description = "Total number of finalized months on record", example = "12")
        Integer totalClosedMonths
) {
}

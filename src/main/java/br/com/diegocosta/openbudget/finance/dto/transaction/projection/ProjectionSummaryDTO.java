package br.com.diegocosta.openbudget.finance.dto.transaction.projection;

import br.com.diegocosta.openbudget.finance.model.enums.FinancialHealthStatus;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

@Schema(description = "Executive health summary and safe daily spending metrics for the current active month")
public record ProjectionSummaryDTO(
        @Schema(description = "Total projected/registered income for current month", example = "10000.00")
        BigDecimal totalMonthlyIncome,

        @Schema(description = "Effective savings target percentage", example = "50.00")
        BigDecimal targetSavingsPercentage,

        @Schema(description = "Configured savings target amount in currency", example = "5000.00")
        BigDecimal targetSavingsAmount,

        @Schema(description = "Projected balance at the end of the current month", example = "6700.00")
        BigDecimal projectedEndBalance,

        @Schema(description = "Projected percentage of income saved at month end", example = "67.00")
        BigDecimal projectedSavingsPercentage,

        @Schema(description = "Discretionary pool remaining for the month without violating savings target", example = "1700.00")
        BigDecimal discretionaryPoolRemaining,

        @Schema(description = "Number of days remaining in the current month (inclusive of today)", example = "17")
        int daysRemainingInMonth,

        @Schema(description = "Safe daily spending allowance for today", example = "100.00")
        BigDecimal safeDailyAllowance,

        @Schema(description = "Amount already spent today", example = "25.00")
        BigDecimal spentToday,

        @Schema(description = "Remaining safe spending allowance for today", example = "75.00")
        BigDecimal remainingToday,

        @Schema(description = "Overall financial health assessment for the month", example = "HEALTHY")
        FinancialHealthStatus healthStatus
) {
}

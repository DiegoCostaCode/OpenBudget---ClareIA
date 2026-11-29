package br.com.diegocosta.openbudget.finance.dto.transaction.projection;

import br.com.diegocosta.openbudget.finance.model.enums.FinancialHealthStatus;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Schema(description = "Executive health summary, safe daily spending metrics for today, and aggregated metrics for the analyzed period")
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

        @Schema(description = "Overall financial health assessment for the current month", example = "HEALTHY")
        FinancialHealthStatus healthStatus,

        @Schema(description = "Start date of the analyzed period for aggregated metrics", example = "2026-11-01")
        LocalDate periodStartDate,

        @Schema(description = "End date of the analyzed period for aggregated metrics", example = "2026-11-30")
        LocalDate periodEndDate,

        @JsonProperty("isCustomPeriod")
        @Schema(description = "Indicates whether a custom startDate/endDate range was requested", example = "false")
        boolean isCustomPeriod,

        @Schema(description = "Real/projected closing balance on today's date", example = "15630.71")
        BigDecimal todayBalance,

        @Schema(description = "Total INCOME within the analyzed period", example = "10000.00")
        BigDecimal periodInflow,

        @Schema(description = "Total EXPENSE within the analyzed period", example = "4350.00")
        BigDecimal periodOutflow,

        @Schema(description = "Lowest projected daily balance within the analyzed period", example = "11280.71")
        BigDecimal minBalance,

        @Schema(description = "Date on which the lowest projected balance occurs within the analyzed period", example = "2026-11-15")
        LocalDate minBalanceDate,

        @Schema(description = "Expense breakdown by category within the analyzed period, sorted descending by total")
        List<CategoryBreakdownDTO> categories,

        @Schema(description = "Upcoming expenses with date > today within the analyzed period, sorted ascending by date")
        List<UpcomingExpenseDTO> upcoming
) {
}

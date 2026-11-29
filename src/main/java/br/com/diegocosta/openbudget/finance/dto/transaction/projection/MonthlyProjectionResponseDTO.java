package br.com.diegocosta.openbudget.finance.dto.transaction.projection;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "Forward cash flow balance projection breakdown with executive health summary")
public record MonthlyProjectionResponseDTO(
        @Schema(description = "Executive health summary and safe daily spending metrics for the current active month")
        ProjectionSummaryDTO summary,

        @Schema(description = "Chronological list of daily balances and transactions")
        List<DailyBalanceResponseDTO> days
) {
    public MonthlyProjectionResponseDTO(List<DailyBalanceResponseDTO> days) {
        this(null, days);
    }
}

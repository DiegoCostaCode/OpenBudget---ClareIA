package br.com.diegocosta.openbudget.finance.dto.transaction.projection;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "12-month forward cash flow and balance projection breakdown")
public record MonthlyProjectionResponseDTO(
        @Schema(description = "Chronological list of daily balances and transactions")
        List<DailyBalanceResponseDTO> days
) {
}

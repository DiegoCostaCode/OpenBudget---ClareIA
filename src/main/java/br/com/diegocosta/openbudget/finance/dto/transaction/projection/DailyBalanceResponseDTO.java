package br.com.diegocosta.openbudget.finance.dto.transaction.projection;

import br.com.diegocosta.openbudget.finance.dto.transaction.TransactionResponseDTO;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Schema(description = "Daily aggregated financial balance and transactions")
public record DailyBalanceResponseDTO(
        @Schema(description = "Calendar date of the balance record", example = "2026-10-25")
        LocalDate date,

        @Schema(description = "Computed progressive balance at the end of this day", example = "2450.75")
        BigDecimal balance,

        @Schema(description = "Transactions registered or scheduled for this date")
        List<TransactionResponseDTO> transactions
) {
}

package br.com.diegocosta.openbudget.dto.transaction.projection;

import br.com.diegocosta.openbudget.dto.transaction.TransactionResponseDTO;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record DailyBalanceResponseDTO(
        LocalDate date,
        BigDecimal balance,
        List<TransactionResponseDTO> transactions
) {
}

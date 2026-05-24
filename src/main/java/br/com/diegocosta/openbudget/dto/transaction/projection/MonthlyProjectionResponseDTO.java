package br.com.diegocosta.openbudget.dto.transaction.projection;

import java.util.List;

public record MonthlyProjectionResponseDTO(
        List<DailyBalanceResponseDTO> days
) {
}

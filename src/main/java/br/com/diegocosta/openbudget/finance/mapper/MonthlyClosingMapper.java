package br.com.diegocosta.openbudget.finance.mapper;

import br.com.diegocosta.openbudget.finance.dto.savings.MonthlyClosingResponseDTO;
import br.com.diegocosta.openbudget.finance.model.MonthlyClosing;
import org.springframework.stereotype.Component;

@Component
public class MonthlyClosingMapper {

    public MonthlyClosingResponseDTO toDTO(MonthlyClosing entity) {
        return new MonthlyClosingResponseDTO(
                entity.getId(),
                entity.getYear(),
                entity.getMonth(),
                entity.getTotalIncome(),
                entity.getTotalExpense(),
                entity.getMonthlyNetSavings(),
                entity.getAccumulatedSavings()
        );
    }
}

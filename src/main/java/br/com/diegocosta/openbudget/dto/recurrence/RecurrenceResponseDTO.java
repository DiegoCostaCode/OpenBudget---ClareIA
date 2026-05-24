package br.com.diegocosta.openbudget.dto.recurrence;

import br.com.diegocosta.openbudget.dto.category.CategoryResponseDTO;
import br.com.diegocosta.openbudget.dto.transaction.TransactionResponseDTO;
import br.com.diegocosta.openbudget.model.enums.TransactionType;
import org.springframework.cglib.core.Local;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record RecurrenceResponseDTO(
    UUID id,
    BigDecimal amount,
    String description,
    TransactionType type,
    LocalDate startDate,
    LocalDate endDate,
    CategoryResponseDTO category,
    List<TransactionResponseDTO> transactions
) {
}

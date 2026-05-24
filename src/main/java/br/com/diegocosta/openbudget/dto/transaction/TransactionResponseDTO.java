package br.com.diegocosta.openbudget.dto.transaction;

import br.com.diegocosta.openbudget.dto.category.CategoryResponseDTO;
import br.com.diegocosta.openbudget.model.enums.TransactionType;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record TransactionResponseDTO(
    UUID id,
    BigDecimal amount,
    String description,
    TransactionType type,
    LocalDate transactionDate,
    CategoryResponseDTO category
) {
}

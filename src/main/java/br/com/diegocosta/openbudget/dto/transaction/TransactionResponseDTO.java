package br.com.diegocosta.openbudget.dto.transaction;

import br.com.diegocosta.openbudget.dto.category.CategoryResponseDTO;
import br.com.diegocosta.openbudget.model.enums.TransactionFrequency;
import br.com.diegocosta.openbudget.model.enums.TransactionType;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Date;
import java.util.UUID;

public record TransactionResponseDTO(
    UUID id,
    BigDecimal amount,
    String description,
    TransactionType type,
    TransactionFrequency frequency,
    LocalDate transactionDate,
    LocalDate transactionEndDate,
    Boolean recurrence,
    CategoryResponseDTO category
) {
}

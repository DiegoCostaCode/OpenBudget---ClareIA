package br.com.diegocosta.openbudget.dto.transaction;

import br.com.diegocosta.openbudget.model.enums.TransactionFrequency;
import br.com.diegocosta.openbudget.model.enums.TransactionType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record TransactionRequestDTO(
        @NotNull(message = "Amount is required")
        @Positive(message = "Amount must be greater than zero")
        BigDecimal amount,

        @NotBlank(message = "Description is required")
        @Size(max = 255, message = "Description must have at most 255 chracters")
        String description,

        @NotNull(message = "Type is required")
        TransactionType type,

        @NotNull(message = "Frequency is required")
        TransactionFrequency frequency,

        @NotNull(message = "Transaction date is required")
        LocalDate transactionDate,

        LocalDate transactionEndDate,

        @NotBlank(message = "Recurrence is required")
        Boolean recurrence,

        String category
) {
}

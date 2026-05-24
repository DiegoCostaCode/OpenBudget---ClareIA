package br.com.diegocosta.openbudget.dto.recurrence;

import br.com.diegocosta.openbudget.model.enums.TransactionFrequency;
import br.com.diegocosta.openbudget.model.enums.TransactionType;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;

public record RecurrenceRequestDTO(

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

        @NotNull(message = "Start date is required")
        LocalDate startDate,

        @Min(value = 1, message = "Occurrences must be at least 1")
        Long occurrences,

        String category
) {

}

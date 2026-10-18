package br.com.diegocosta.openbudget.finance.dto.category;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Category creation payload")
public record CategoryRequestDTO(

        @Schema(description = "Name of the financial category", example = "Groceries", minLength = 3, maxLength = 20)
        @NotBlank(message = "Category must receive a name")
        @Size(min = 3, max = 20, message = "Category name must have between 3 and 20 caracters")
        String name
) { }

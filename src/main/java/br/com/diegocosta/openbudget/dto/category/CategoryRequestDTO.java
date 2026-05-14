package br.com.diegocosta.openbudget.dto.category;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CategoryRequestDTO(

        @NotBlank(message = "Category must receive a name")
        @Size(min = 3, max = 20, message = "Category name must have between 3 and 20 caracters")
        String name
) { }

package br.com.diegocosta.openbudget.finance.controller;

import br.com.diegocosta.openbudget.finance.dto.category.CategoryRequestDTO;
import br.com.diegocosta.openbudget.finance.dto.category.CategoryResponseDTO;
import br.com.diegocosta.openbudget.finance.service.CategoryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.AllArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/category")
@AllArgsConstructor
@Tag(name = "Categories", description = "Endpoints for managing custom categories for expenses and income")
public class CategoryController {

    private final CategoryService categoryService;

    @Operation(
            summary = "Create a new category",
            description = "Creates a category associated with the current authenticated user. Category names are used to tag transactions and recurring entries."
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "201",
                    description = "Category successfully created.",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = CategoryResponseDTO.class))
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid payload constraints (e.g., category name length not between 3 and 20 characters)."
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized. Active session cookie is required."
            )
    })
    @PostMapping("/")
    public ResponseEntity<CategoryResponseDTO> saveCategory(@Valid @RequestBody CategoryRequestDTO categoryRequestDTO){
        return new ResponseEntity<>(
                categoryService.createCategory(categoryRequestDTO),
                HttpStatus.CREATED
        );
    }

    @Operation(
            summary = "List all user categories",
            description = "Retrieves all categories owned by the currently authenticated user."
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "List of categories retrieved successfully.",
                    content = @Content(
                            mediaType = "application/json",
                            array = @ArraySchema(schema = @Schema(implementation = CategoryResponseDTO.class))
                    )
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized. Active session cookie is required."
            )
    })
    @GetMapping("/")
    public ResponseEntity<List<CategoryResponseDTO>> findUsersCategories(){
        return ResponseEntity.ok(
                categoryService.findUsersCategories()
        );
    }
}

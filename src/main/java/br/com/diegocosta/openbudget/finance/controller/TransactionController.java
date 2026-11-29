package br.com.diegocosta.openbudget.finance.controller;

import br.com.diegocosta.openbudget.finance.dto.transaction.TransactionPatchRequestDTO;
import br.com.diegocosta.openbudget.finance.dto.transaction.projection.MonthlyProjectionResponseDTO;
import br.com.diegocosta.openbudget.finance.dto.transaction.TransactionRequestDTO;
import br.com.diegocosta.openbudget.finance.dto.transaction.TransactionResponseDTO;
import br.com.diegocosta.openbudget.finance.service.TransactionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.persistence.EntityNotFoundException;
import jakarta.validation.Valid;
import lombok.AllArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/transaction")
@AllArgsConstructor
@Tag(name = "Transactions", description = "Endpoints for individual financial transactions (income & expenses) and cash flow projections")
public class TransactionController {

    private final TransactionService transactionService;

    @Operation(
            summary = "Create a single transaction",
            description = "Registers a single financial entry (either INCOME or EXPENSE). Optionally links it to a user category and/or a parent recurrence."
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "201",
                    description = "Transaction created successfully.",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = TransactionResponseDTO.class))
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid payload constraints (e.g., negative amount, missing description, invalid date)."
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized. Active session cookie is required."
            )
    })
    @PostMapping("/")
    public ResponseEntity<TransactionResponseDTO> saveTransaction(@Valid @RequestBody TransactionRequestDTO transactionRequestDTO){

        TransactionResponseDTO transactionResponseDTO = transactionService.createTransaction(transactionRequestDTO);

        return new ResponseEntity<>(transactionResponseDTO, HttpStatus.CREATED);
    }

    @Operation(
            summary = "List all transactions for the authenticated user",
            description = "Retrieves all transactions registered by the current user."
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Transactions list retrieved successfully.",
                    content = @Content(
                            mediaType = "application/json",
                            array = @ArraySchema(schema = @Schema(implementation = TransactionResponseDTO.class))
                    )
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized. Active session cookie is required."
            )
    })
    @GetMapping("/")
    public ResponseEntity<List<TransactionResponseDTO>> findUsersTransactions(){
        return ResponseEntity.ok(
                transactionService.findUsersTransactions()
        );
    }

    @Operation(
            summary = "Update an existing transaction",
            description = "Updates amount, description, type, date, or category for a specific transaction owned by the user."
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Transaction updated successfully.",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = TransactionResponseDTO.class))
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid payload constraints."
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized. Active session cookie is required."
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Transaction not found for the given ID under the current user."
            )
    })
    @PutMapping("/{transactionId}")
    public ResponseEntity<TransactionResponseDTO> updateTransaction(
            @Parameter(description = "UUID of the transaction to update", required = true)
            @PathVariable UUID transactionId,
            @Valid @RequestBody TransactionRequestDTO transactionRequestDTO
    ){
        return ResponseEntity.ok(
                transactionService.updateTransaction(transactionId, transactionRequestDTO)
        );
    }

    @Operation(
            summary = "Partially update an existing transaction",
            description = "Updates one or more fields (amount, description, type, transactionDate, category, recurrence) of a specific transaction owned by the authenticated user."
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Transaction patched successfully.",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = TransactionResponseDTO.class))
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid payload constraints."
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized. Active session cookie is required."
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Transaction not found for the given ID under the current user."
            )
    })
    @PatchMapping("/{transactionId}")
    public ResponseEntity<TransactionResponseDTO> patchTransaction(
            @Parameter(description = "UUID of the transaction to patch", required = true)
            @PathVariable UUID transactionId,
            @Valid @RequestBody TransactionPatchRequestDTO transactionPatchRequestDTO
    ){
        return ResponseEntity.ok(
                transactionService.patchTransaction(transactionId, transactionPatchRequestDTO)
        );
    }

    @Operation(
            summary = "Generate cash flow balance projection",
            description = "Computes continuous daily running balances and summary metrics over either a rolling horizon (?days=30|90|365) or a custom date interval (?startDate=YYYY-MM-DD&endDate=YYYY-MM-DD, up to 366 days)."
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Cash flow balance projection successfully generated.",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = MonthlyProjectionResponseDTO.class))
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid date range (missing pair, endDate < startDate, invalid ISO date, or interval > 366 days)."
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized. Active session cookie is required."
            )
    })
    @GetMapping("/generateview/")
    public ResponseEntity<MonthlyProjectionResponseDTO> generateView(
            @Parameter(description = "Number of days to project ahead when startDate/endDate are omitted (e.g. 30, 90, 365)", example = "30")
            @RequestParam(defaultValue = "30") int days,
            @Parameter(description = "Custom period start date in ISO format (YYYY-MM-DD). Must be provided together with endDate.", example = "2026-11-01")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @Parameter(description = "Custom period end date in ISO format (YYYY-MM-DD). Must be >= startDate and span at most 366 days.", example = "2026-11-30")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate
    ){
        return ResponseEntity.ok(
                transactionService.generateProjection(days, startDate, endDate)
        );
    }

    @Operation(
            summary = "Delete a transaction",
            description = "Permanently removes a specific transaction owned by the authenticated user."
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Transaction deleted successfully.",
                    content = @Content(mediaType = "text/plain", schema = @Schema(type = "string", example = "Transaction 'a1b2c3d4-...' deleted successfully"))
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized. Active session cookie is required."
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Transaction not found."
            )
    })
    @DeleteMapping("/{transactionId}")
    public ResponseEntity<String> deleteTransaction(
            @Parameter(description = "UUID of the transaction to delete", required = true)
            @PathVariable UUID transactionId
    ){

        try {
            transactionService.deleteTransaction(transactionId);

        } catch (EntityNotFoundException e) {
            return new ResponseEntity<>(
                    "Transaction not found for id '%s'".formatted(transactionId),
                    HttpStatus.NOT_FOUND
            );
        }

        return ResponseEntity.ok("Transaction '%s' deleted successfully".formatted(transactionId));
    }
}

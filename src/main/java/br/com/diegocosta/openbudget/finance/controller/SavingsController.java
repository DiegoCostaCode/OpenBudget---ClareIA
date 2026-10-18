package br.com.diegocosta.openbudget.finance.controller;

import br.com.diegocosta.openbudget.finance.dto.savings.MonthlyClosingResponseDTO;
import br.com.diegocosta.openbudget.finance.dto.savings.SavingsSummaryResponseDTO;
import br.com.diegocosta.openbudget.finance.service.SavingsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/savings")
@RequiredArgsConstructor
@Tag(name = "Savings", description = "Endpoints for monthly financial closings, savings statement, and accumulated wealth reserve")
public class SavingsController {

    private final SavingsService savingsService;

    @Operation(
            summary = "Get monthly savings closing statement",
            description = "Retrieves the historical statement of all finalized closed months on-demand. Consolidates total income, expenses, monthly net savings, and running accumulated wealth."
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Monthly savings statement retrieved successfully.",
                    content = @Content(
                            mediaType = "application/json",
                            array = @ArraySchema(schema = @Schema(implementation = MonthlyClosingResponseDTO.class))
                    )
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized. Active session cookie is required."
            )
    })
    @GetMapping("/history/")
    public ResponseEntity<List<MonthlyClosingResponseDTO>> getSavingsHistory() {
        return ResponseEntity.ok(savingsService.getSavingsHistory());
    }

    @Operation(
            summary = "Get current savings and reserve summary",
            description = "Retrieves an executive summary of the user's current accumulated savings, the net result of the last finalized month, and total closed cycles."
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Savings summary retrieved successfully.",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = SavingsSummaryResponseDTO.class))
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized. Active session cookie is required."
            )
    })
    @GetMapping("/summary/")
    public ResponseEntity<SavingsSummaryResponseDTO> getSavingsSummary() {
        return ResponseEntity.ok(savingsService.getSavingsSummary());
    }
}

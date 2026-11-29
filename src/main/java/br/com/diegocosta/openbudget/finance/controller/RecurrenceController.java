package br.com.diegocosta.openbudget.finance.controller;

import br.com.diegocosta.openbudget.finance.dto.recurrence.RecurrencePatchRequestDTO;
import br.com.diegocosta.openbudget.finance.dto.recurrence.RecurrenceRequestDTO;
import br.com.diegocosta.openbudget.finance.dto.recurrence.RecurrenceResponseDTO;
import br.com.diegocosta.openbudget.finance.service.RecurrenceService;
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
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/recurrence")
@AllArgsConstructor
@Tag(name = "Recurrences", description = "Endpoints for scheduled recurring transactions (daily, weekly, monthly, yearly) and automatic transaction generation")
public class RecurrenceController {

    private final RecurrenceService recurrenceService;

    @Operation(
            summary = "Create a recurring payment schedule",
            description = "Creates a new recurrence plan and automatically materializes future transaction entries across the active projection window (up to 12 months)."
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "201",
                    description = "Recurrence successfully created with generated future transactions.",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = RecurrenceResponseDTO.class))
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid payload constraints (e.g., negative amount, invalid frequency, or occurrences < 1)."
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized. Active session cookie is required."
            )
    })
    @PostMapping("/")
    public ResponseEntity<RecurrenceResponseDTO> createRecurrence(@Valid @RequestBody RecurrenceRequestDTO recurrenceRequestDTO) {

        return new ResponseEntity<>(
                recurrenceService.createRecurrence(
                        recurrenceRequestDTO
                ),
                HttpStatus.CREATED
        );
    }

    @Operation(
            summary = "List all user recurrences",
            description = "Retrieves all recurring payment schedules created by the authenticated user, including their materialized transactions."
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "List of recurrences retrieved successfully.",
                    content = @Content(
                            mediaType = "application/json",
                            array = @ArraySchema(schema = @Schema(implementation = RecurrenceResponseDTO.class))
                    )
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized. Active session cookie is required."
            )
    })
    @GetMapping("/")
    public ResponseEntity<List<RecurrenceResponseDTO>> getAllRecurrences() {
        return ResponseEntity.ok(
                recurrenceService.findAllUserRecurrences()
        );
    }

    @Operation(
            summary = "Get recurrence by ID",
            description = "Retrieves details and child transactions of a specific recurrence rule owned by the user."
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Recurrence details retrieved successfully.",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = RecurrenceResponseDTO.class))
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized. Active session cookie is required."
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Recurrence record not found for the provided ID."
            )
    })
    @GetMapping("/{recurrenceId}")
    public ResponseEntity<Object> getRecurrence(
            @Parameter(description = "UUID of the recurrence schedule to retrieve", required = true)
            @PathVariable UUID recurrenceId
    ) {

      try {
          RecurrenceResponseDTO recurrenceResponseDTO = recurrenceService.findRecurrenceByRecurrenceId(recurrenceId);
          return ResponseEntity.ok(recurrenceResponseDTO);

      } catch (EntityNotFoundException e ) {
          return new ResponseEntity<>(
                  "Recurrence record not found for id '%s'".formatted(recurrenceId),
                  HttpStatus.NOT_FOUND
          );
      }

    }


    @Operation(
            summary = "Update a recurring payment schedule",
            description = "Updates the recurrence schedule and synchronizes all future transactions from today onwards. Past transactions are preserved."
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Recurrence and future transactions updated successfully.",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = RecurrenceResponseDTO.class))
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
                    description = "Recurrence record not found for the provided ID."
            )
    })
    @PutMapping("/{recurrenceId}")
    public ResponseEntity<RecurrenceResponseDTO> updateRecurrence(
            @Parameter(description = "UUID of the recurrence schedule to update", required = true)
            @PathVariable UUID recurrenceId,
            @Valid @RequestBody RecurrenceRequestDTO recurrenceRequestDTO
    ){
        return ResponseEntity.ok(
                recurrenceService.updateRecurrence(recurrenceId, recurrenceRequestDTO)
        );
    }

    @Operation(
            summary = "Partially update or pause/reactivate a recurrence schedule",
            description = "Pauses (active=false), reactivates (active=true), or updates specific fields of a recurring rule owned by the authenticated user. Pausing removes future materialized entries while preserving history; reactivating regenerates future entries."
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Recurrence patched successfully.",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = RecurrenceResponseDTO.class))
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
                    description = "Recurrence record not found for the provided ID."
            )
    })
    @PatchMapping("/{recurrenceId}")
    public ResponseEntity<RecurrenceResponseDTO> patchRecurrence(
            @Parameter(description = "UUID of the recurrence schedule to patch", required = true)
            @PathVariable UUID recurrenceId,
            @Valid @RequestBody RecurrencePatchRequestDTO recurrencePatchRequestDTO
    ){
        return ResponseEntity.ok(
                recurrenceService.patchRecurrence(recurrenceId, recurrencePatchRequestDTO)
        );
    }

    @Operation(
            summary = "Delete recurrence and child transactions",
            description = "Deletes a recurrence schedule and cascades deletion to all child transactions previously generated by it."
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Recurrence and its associated transactions deleted successfully.",
                    content = @Content(mediaType = "text/plain", schema = @Schema(type = "string", example = "Recurrence 'a1b2c3d4-...' deleted successfully"))
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized. Active session cookie is required."
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Recurrence not found."
            )
    })
    @DeleteMapping("/{recurrenceId}")
    public ResponseEntity<String> deleteRecurrence(
            @Parameter(description = "UUID of the recurrence schedule to delete", required = true)
            @PathVariable UUID recurrenceId
    ){

        recurrenceService.deleteRecurrence(recurrenceId);

        return ResponseEntity.ok("Recurrence '%s' deleted successfully".formatted(recurrenceId));
    }

}

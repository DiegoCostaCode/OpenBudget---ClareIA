package br.com.diegocosta.openbudget.controller;

import br.com.diegocosta.openbudget.dto.recurrence.RecurrenceRequestDTO;
import br.com.diegocosta.openbudget.dto.recurrence.RecurrenceResponseDTO;
import br.com.diegocosta.openbudget.service.RecurrenceService;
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
public class RecurrenceController {

    private final RecurrenceService recurrenceService;

    @PostMapping("/")
    public ResponseEntity<RecurrenceResponseDTO> createRecurrence(@Valid @RequestBody RecurrenceRequestDTO recurrenceRequestDTO) {

        return new ResponseEntity<>(
                recurrenceService.createRecurrence(
                        recurrenceRequestDTO
                ),
                HttpStatus.CREATED
        );
    }

    @GetMapping("/")
    public ResponseEntity<List<RecurrenceResponseDTO>> getAllRecurrences() {
        return ResponseEntity.ok(
                recurrenceService.findAllUserRecurrences()
        );
    }

    @GetMapping("/{recurrenceId}")
    public ResponseEntity<Object> getRecurrence(@PathVariable UUID recurrenceId) {

      try {
          RecurrenceResponseDTO recurrenceResponseDTO = recurrenceService.findRecurrenceByRecurrenceId(recurrenceId);
          return ResponseEntity.ok(recurrenceResponseDTO);

      } catch (EntityNotFoundException e ) {
          return new ResponseEntity<>(
                  "Recurrence record not found for id '%s'".formatted(recurrenceId),
                  HttpStatus.NOT_FOUND
          );
      }

    };

    @DeleteMapping("/{recurrenceId}")
    public ResponseEntity<String> deleteRecurrence(@PathVariable UUID recurrenceId){

        recurrenceService.deleteRecurrence(recurrenceId);

        return ResponseEntity.ok("Recurrence '%s' deleted successfully".formatted(recurrenceId));
    }

}

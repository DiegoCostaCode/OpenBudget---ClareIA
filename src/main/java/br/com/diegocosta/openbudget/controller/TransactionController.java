package br.com.diegocosta.openbudget.controller;

import br.com.diegocosta.openbudget.dto.transaction.projection.MonthlyProjectionResponseDTO;
import br.com.diegocosta.openbudget.dto.transaction.TransactionRequestDTO;
import br.com.diegocosta.openbudget.dto.transaction.TransactionResponseDTO;
import br.com.diegocosta.openbudget.service.TransactionService;
import jakarta.persistence.EntityNotFoundException;
import jakarta.validation.Valid;
import lombok.AllArgsConstructor;
import org.hibernate.sql.Delete;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController()
@RequestMapping("/transaction")
@AllArgsConstructor
public class TransactionController {

    private final TransactionService transactionService;

    @PostMapping("/")
    public ResponseEntity<TransactionResponseDTO> saveTransaction(@Valid @RequestBody TransactionRequestDTO transactionRequestDTO){

        TransactionResponseDTO transactionResponseDTO = transactionService.createTransaction(transactionRequestDTO);

        return new ResponseEntity<>(transactionResponseDTO, HttpStatus.CREATED);
    }

    @GetMapping("/")
    public ResponseEntity<List<TransactionResponseDTO>> findUsersTransactions(){
        return ResponseEntity.ok(
                transactionService.findUsersTransactions()
        );
    }

    @PutMapping("/{transactionId}")
    public ResponseEntity<TransactionResponseDTO> updateTransaction(@Valid @PathVariable UUID transactionId, @RequestBody TransactionRequestDTO transactionRequestDTO){
        return ResponseEntity.ok(
                transactionService.updateTransaction(transactionId, transactionRequestDTO)
        );
    }

    @GetMapping("/generateview/")
    public ResponseEntity<MonthlyProjectionResponseDTO> generateView(){
        return ResponseEntity.ok(
                transactionService.generateMonthlyProjection()
        );
    }

    @DeleteMapping("/{transactionId}")
    public ResponseEntity<String> deleteTransaction(@PathVariable UUID transactionId){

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

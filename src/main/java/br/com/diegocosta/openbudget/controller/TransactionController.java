package br.com.diegocosta.openbudget.controller;

import br.com.diegocosta.openbudget.dto.transaction.TransactionRequestDTO;
import br.com.diegocosta.openbudget.dto.transaction.TransactionResponseDTO;
import br.com.diegocosta.openbudget.service.TransactionService;
import jakarta.validation.Valid;
import lombok.AllArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController()
@RequestMapping("/transaction/")
@AllArgsConstructor
public class TransactionController {

    private final TransactionService transactionService;

    @PostMapping("/")
    public ResponseEntity<TransactionResponseDTO> saveTransaction(@Valid @RequestBody TransactionRequestDTO transactionRequestDTO){

        TransactionResponseDTO transactionResponseDTO = transactionService.saveTransaction(transactionRequestDTO);

        return new ResponseEntity<>(transactionResponseDTO, HttpStatus.CREATED);
    }

    @GetMapping("/")
    public ResponseEntity<List<TransactionResponseDTO>> saveTransaction(){
        return ResponseEntity.ok(
                transactionService.findUsersTransactions()
        );
    }
}

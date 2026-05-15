package br.com.diegocosta.openbudget.service;

import br.com.diegocosta.openbudget.dto.transaction.TransactionRequestDTO;
import br.com.diegocosta.openbudget.dto.transaction.TransactionResponseDTO;
import br.com.diegocosta.openbudget.mapper.TransactionMapper;
import br.com.diegocosta.openbudget.model.Transaction;
import br.com.diegocosta.openbudget.model.User;
import br.com.diegocosta.openbudget.repositories.TransactionRepository;
import lombok.AllArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@AllArgsConstructor
public class TransactionService {

    private final TransactionRepository transactionRepository;
    private final TransactionMapper transactionMapper;
    private final AuthService authService;

    private void validateRecurrence(TransactionRequestDTO dto) {

        if (Boolean.TRUE.equals(dto.recurrence())) {

            if (dto.frequency() == null){
                throw new IllegalArgumentException(
                        "Frequency is required for recurring transactions"
                );
            }

        } else {

            if (dto.frequency() != null || dto.transactionEndDate() != null){
                throw new IllegalArgumentException(
                        "Non-recurring transactions cannot have frequency or end date"
                );
            }
        }
    }

    public List<TransactionResponseDTO> findUsersTransactions(){

        User user = authService.getAutheticatedUser();

        return transactionRepository.findByUser_Id(user.getId())
                .stream()
                .map(transaction -> transactionMapper.toDTO(transaction))
                .toList();
    }

    public TransactionResponseDTO saveTransaction(TransactionRequestDTO transactionRequestDTO){

        validateRecurrence(transactionRequestDTO);

        User user = authService.getAutheticatedUser();

        Transaction transaction = transactionMapper.toEntity(transactionRequestDTO);

        transaction.setUser(user);

        transactionRepository.save(transaction);

        return transactionMapper.toDTO(transaction);
    }
}

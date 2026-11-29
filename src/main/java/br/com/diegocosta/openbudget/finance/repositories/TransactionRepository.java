package br.com.diegocosta.openbudget.finance.repositories;

import br.com.diegocosta.openbudget.finance.model.Transaction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface TransactionRepository extends JpaRepository<Transaction, UUID> {

    List<Transaction> findByUser_Id(UUID userId);

    Optional<Transaction> findByIdAndUser_Id(UUID id, UUID userId);
    
    List<Transaction> findByUser_IdAndTransactionDateBetweenOrderByTransactionDateAsc(UUID userId, LocalDate transactionDateAfter, LocalDate transactionDateUntill);

    List<Transaction> findByUser_IdAndTransactionDateLessThanEqualOrderByTransactionDateAsc(UUID userId, LocalDate transactionDate);

    Optional<Transaction> findByRecurrence_IdAndTransactionDate(UUID recurrenceId, LocalDate transactionDate);

    List<Transaction> findByRecurrence_IdAndTransactionDateGreaterThanEqual(UUID recurrenceId, LocalDate transactionDate);

    void deleteByRecurrence_IdAndTransactionDateGreaterThanEqual(UUID recurrenceId, LocalDate transactionDate);
}

package br.com.diegocosta.openbudget.finance.service;
    

import br.com.diegocosta.openbudget.auth.service.AuthService;
    import br.com.diegocosta.openbudget.finance.dto.transaction.projection.DailyBalanceResponseDTO;
    import br.com.diegocosta.openbudget.finance.dto.transaction.projection.MonthlyProjectionResponseDTO;
    import br.com.diegocosta.openbudget.finance.dto.transaction.TransactionRequestDTO;
    import br.com.diegocosta.openbudget.finance.dto.transaction.TransactionResponseDTO;
    import br.com.diegocosta.openbudget.finance.mapper.TransactionMapper;
    import br.com.diegocosta.openbudget.finance.model.Category;
    import br.com.diegocosta.openbudget.finance.model.Recurrence;
    import br.com.diegocosta.openbudget.finance.model.Transaction;
    import br.com.diegocosta.openbudget.auth.model.User;
    import br.com.diegocosta.openbudget.finance.model.enums.TransactionType;
    import br.com.diegocosta.openbudget.finance.repositories.RecurrencesRepository;
    import br.com.diegocosta.openbudget.finance.repositories.TransactionRepository;
    import jakarta.persistence.EntityNotFoundException;
    import lombok.RequiredArgsConstructor;
    import org.springframework.beans.factory.annotation.Value;
    import org.springframework.stereotype.Service;
    
    import java.math.BigDecimal;
    import java.time.LocalDate;
    import java.time.temporal.TemporalAdjusters;
    import java.util.ArrayList;
    import java.util.List;
    import java.util.Map;
    import java.util.UUID;
    import java.util.stream.Collectors;
    
    @Service
    @RequiredArgsConstructor
    public class TransactionService {

        @Value("${app.recurrence.projection-window-months}")
        private int projectionWindowMonths;
    
        private final TransactionRepository transactionRepository;
        private final RecurrencesRepository recurrencesRepository;
        private final CategoryService categoryService;
        private final TransactionMapper transactionMapper;
        private final AuthService authService;

        public TransactionResponseDTO createTransaction(TransactionRequestDTO transactionRequestDTO){
    
            User user = authService.getAutheticatedUser();
            Recurrence recurrence = null;

            if (transactionRequestDTO.recurrence() != null){
                recurrence = recurrencesRepository.findByIdAndUser_Id(transactionRequestDTO.recurrence(), user.getId()).orElseThrow(
                        ()-> new EntityNotFoundException("Recurrence record not found")
                );
            }

            Transaction transaction = transactionMapper.toEntity(transactionRequestDTO);

            transaction.setRecurrence(recurrence);
            transaction.setUser(user);
    
            transactionRepository.save(transaction);

            return transactionMapper.toDTO(transaction);
        }

        public TransactionResponseDTO updateTransaction(UUID transactionId, TransactionRequestDTO transactionRequestDTO){

            User user = authService.getAutheticatedUser();

            Category category = null;
            Recurrence recurrence = null;

            Transaction transaction = transactionRepository.findByIdAndUser_Id(transactionId, user.getId()).orElseThrow(
                    ()-> new EntityNotFoundException("Transaction not found")
            );

            transaction.setAmount(transactionRequestDTO.amount());
            transaction.setDescription(transactionRequestDTO.description());
            transaction.setType(transactionRequestDTO.type());
            transaction.setTransactionDate(transactionRequestDTO.transactionDate());

            if (transactionRequestDTO.category() != null && !transactionRequestDTO.category().isBlank()){
                category = categoryService.findByUser(transactionRequestDTO.category());

                transaction.setCategory(category);
            } else {
                transaction.setCategory(null);
            }

            if (transactionRequestDTO.recurrence() != null){
                recurrence = recurrencesRepository.findByIdAndUser_Id(transactionRequestDTO.recurrence(), user.getId()).orElseThrow(
                        ()-> new EntityNotFoundException("Recurrence record not found")
                );

                transaction.setRecurrence(recurrence);
            }

            return transactionMapper.toDTO(transactionRepository.save(transaction));
        }

        public List<TransactionResponseDTO> findUsersTransactions(){
    
            User user = authService.getAutheticatedUser();
    
            return transactionRepository.findByUser_Id(user.getId())
                    .stream()
                    .map(transaction -> transactionMapper.toDTO(transaction))
                    .toList();
        }

        private Transaction findTransactionById(UUID transactionId){

            User user = authService.getAutheticatedUser();

            return transactionRepository.findByIdAndUser_Id(transactionId, user.getId()).orElseThrow(
                    ()-> new EntityNotFoundException("Transaction not found")
            );
        }

        public void deleteTransaction(UUID transactionId){

            Transaction transaction = findTransactionById(transactionId);

            transactionRepository.delete(transaction);
        }

        public Transaction existsByRecurrenceAndTransactionDate(UUID recurrenceId, LocalDate transactionDate){
            return transactionRepository.findByRecurrence_IdAndTransactionDate(
                    recurrenceId,
                    transactionDate
            ).orElse(null);
        }

        public void deleteFutureTransactionsByRecurrence(UUID recurrenceId, LocalDate fromDate){
            transactionRepository.deleteByRecurrence_IdAndTransactionDateGreaterThanEqual(recurrenceId, fromDate);
        }

        public void updateFutureTransactionsByRecurrence(UUID recurrenceId, LocalDate fromDate, BigDecimal amount, String description, TransactionType type, Category category){
            List<Transaction> futureTransactions = transactionRepository.findByRecurrence_IdAndTransactionDateGreaterThanEqual(recurrenceId, fromDate);

            for (Transaction t : futureTransactions) {
                t.setAmount(amount);
                t.setDescription(description);
                t.setType(type);
                t.setCategory(category);
            }

            transactionRepository.saveAll(futureTransactions);
        }

        private BigDecimal getUserCurrentBalance(UUID user){
            return sumTransactions(user, null, LocalDate.now());
        }
    
        private BigDecimal sumTransactions(UUID user_id, LocalDate from, LocalDate to){
    
            List<Transaction> transactions = transactionRepository.findByUser_IdAndTransactionDateBetweenOrderByTransactionDateAsc(
                    user_id,
                    from,
                    to
            );
    
            return transactions.stream()
                    .map(transaction -> {
    
                        if(transaction.getType() == TransactionType.EXPENSE) {
                            return transaction.getAmount().negate();
                        }
                        return transaction.getAmount();
                    })
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
        };
    
        public MonthlyProjectionResponseDTO generateProjection() {
            return generateProjection(30);
        }

        public MonthlyProjectionResponseDTO generateProjection(int days) {

            User user = authService.getAutheticatedUser();

            int safeDays = days > 0 ? days : 30;

            LocalDate fromTheStartOfMonth = user.getCreatedAt().toLocalDate().with(TemporalAdjusters.firstDayOfMonth());
            LocalDate untillTheDateInRangeOf = LocalDate.now().plusDays(safeDays);

            if (untillTheDateInRangeOf.isBefore(fromTheStartOfMonth)) {
                untillTheDateInRangeOf = fromTheStartOfMonth.plusDays(safeDays);
            }
    
            List<Transaction> allTransactionsFound = transactionRepository
                    .findByUser_IdAndTransactionDateBetweenOrderByTransactionDateAsc(
                            user.getId(),
                            fromTheStartOfMonth,
                            untillTheDateInRangeOf
                    );
    
            Map<LocalDate, List<Transaction>> transactionsByDay = allTransactionsFound.stream()
                    .collect(Collectors.groupingBy(Transaction::getTransactionDate));
    
            List<DailyBalanceResponseDTO> daysList = new ArrayList<>();
            BigDecimal runningBalance = getUserCurrentBalance(user.getId());
            int lastMonthRecord = 0;
    
            for (LocalDate date = fromTheStartOfMonth.withDayOfMonth(1); !date.isAfter(untillTheDateInRangeOf); date = date.plusDays(1)) {

                if (date.getMonthValue() != lastMonthRecord) {
                    runningBalance = runningBalance.subtract(runningBalance);
                }
    
                List<Transaction> dayTransactions = transactionsByDay.getOrDefault(date, List.of());
    
                for (Transaction t : dayTransactions) {
                    runningBalance = t.getType() == TransactionType.EXPENSE
                            ? runningBalance.subtract(t.getAmount())
                            : runningBalance.add(t.getAmount());
                }
    
                List<TransactionResponseDTO> transactionResponses = dayTransactions.stream()
                        .map(transactionMapper::toDTO)
                        .toList();
    
                daysList.add(new DailyBalanceResponseDTO(
                        date,
                        runningBalance,
                        transactionResponses)
                );

                lastMonthRecord = date.getMonthValue();
            }
    
            return new MonthlyProjectionResponseDTO(daysList);
        }

    }

package br.com.diegocosta.openbudget.service;

import br.com.diegocosta.openbudget.dto.recurrence.RecurrenceRequestDTO;
import br.com.diegocosta.openbudget.dto.recurrence.RecurrenceResponseDTO;
import br.com.diegocosta.openbudget.dto.transaction.TransactionRequestDTO;
import br.com.diegocosta.openbudget.mapper.RecurrenceMapper;
import br.com.diegocosta.openbudget.model.Recurrence;
import br.com.diegocosta.openbudget.model.Transaction;
import br.com.diegocosta.openbudget.model.User;
import br.com.diegocosta.openbudget.repositories.RecurrencesRepository;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cglib.core.Local;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class RecurrenceService {

    @Value("${app.recurrence.projection-window-months}")
    private int projectionWindowMonths;

    private final RecurrencesRepository recurrencesRepository;
    private final RecurrenceMapper recurrenceMapper;
    private final TransactionService transactionService;
    private final AuthService authService;

    private void generateTransactions(Recurrence recurrence) {

        LocalDate limit = recurrence.getStartDate().plusMonths(projectionWindowMonths);

        if (recurrence.getEndDate() != null && recurrence.getEndDate().isBefore(limit)) {
            limit = recurrence.getEndDate();
        }

        LocalDate current = recurrence.getStartDate();

        while (!current.isAfter(limit)) {

            if (!current.isBefore(LocalDate.now())) {

                Transaction transaction = transactionService.existsByRecurrenceAndTransactionDate(
                        recurrence.getId(), current
                );

                if (transaction == null) {

                    TransactionRequestDTO transactionDTO = new TransactionRequestDTO(
                            recurrence.getAmount(),
                            recurrence.getDescription(),
                            recurrence.getType(),
                            current,
                            recurrence.getCategory().getName(),
                            recurrence.getId()
                    );

                    transactionService.createTransaction(transactionDTO);
                }
            }

            current = switch (recurrence.getFrequency()) {
                case DAILY   -> current.plusDays(1);
                case WEEKLY  -> current.plusWeeks(1);
                case MONTHLY -> current.plusMonths(1);
                case YEARLY  -> current.plusYears(1);
            };
        }
    }

    private Recurrence findRecurrenceById(UUID recurrenceId) {

        User user = authService.getAutheticatedUser();

        return recurrencesRepository.findByIdAndUser_Id(recurrenceId, user.getId()).orElseThrow(
                () -> new EntityNotFoundException("Recurrence record not found")
        );
    }

    public RecurrenceResponseDTO findRecurrenceByRecurrenceId(UUID recurrenceId) {

        Recurrence recurrence = findRecurrenceById(recurrenceId);

        return recurrenceMapper.toDTO(recurrence);
    }

    public List<RecurrenceResponseDTO> findAllUserRecurrences(){

        User user = authService.getAutheticatedUser();

        List<Recurrence> recurrences = recurrencesRepository.findAllByUser_Id(user.getId());

        if (recurrences.isEmpty()) {
            return List.of();
        }

        return recurrences.stream()
                .map(recurrence -> recurrenceMapper.toDTO(recurrence))
                .toList();
    }

    @Transactional
    public RecurrenceResponseDTO createRecurrence(RecurrenceRequestDTO requestDTO){

        User user = authService.getAutheticatedUser();

        Recurrence recurrence = recurrenceMapper.toEntity(requestDTO);
        recurrence.setUser(user);
        recurrence.advanceNextExecutionDate();

        recurrencesRepository.save(recurrence);

        generateTransactions(recurrence);

        recurrencesRepository.flush();

        return recurrenceMapper.toDTO(recurrence);
    }

    @Transactional
    public void deleteRecurrence(UUID recurrenceId){

        Recurrence recurrence = findRecurrenceById(recurrenceId);

        recurrencesRepository.delete(recurrence);
    }

}

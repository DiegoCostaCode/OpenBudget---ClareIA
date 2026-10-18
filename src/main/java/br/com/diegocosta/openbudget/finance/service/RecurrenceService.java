package br.com.diegocosta.openbudget.finance.service;


import br.com.diegocosta.openbudget.auth.service.AuthService;
import br.com.diegocosta.openbudget.finance.dto.recurrence.RecurrenceRequestDTO;
import br.com.diegocosta.openbudget.finance.dto.recurrence.RecurrenceResponseDTO;
import br.com.diegocosta.openbudget.finance.dto.transaction.TransactionRequestDTO;
import br.com.diegocosta.openbudget.finance.mapper.RecurrenceMapper;
import br.com.diegocosta.openbudget.finance.model.Category;
import br.com.diegocosta.openbudget.finance.model.Recurrence;
import br.com.diegocosta.openbudget.finance.model.Transaction;
import br.com.diegocosta.openbudget.auth.model.User;
import br.com.diegocosta.openbudget.finance.repositories.RecurrencesRepository;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class RecurrenceService {

    @Value("${app.recurrence.projection-window-months}")
    private int projectionWindowMonths;

    private final RecurrencesRepository recurrencesRepository;
    private final RecurrenceMapper recurrenceMapper;
    private final TransactionService transactionService;
    private final CategoryService categoryService;
    private final AuthService authService;

    private void generateTransactions(Recurrence recurrence) {

        LocalDate limit = recurrence.getStartDate().plusMonths(projectionWindowMonths);

        if (recurrence.getEndDate() != null && recurrence.getEndDate().isBefore(limit)) {
            limit = recurrence.getEndDate();
        }

        LocalDate current = recurrence.getStartDate();

        String categoryName = Optional.ofNullable(recurrence.getCategory())
                .map(Category::getName)
                .orElse(null);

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
                            categoryName,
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
    public RecurrenceResponseDTO updateRecurrence(UUID recurrenceId, RecurrenceRequestDTO requestDTO){

        Recurrence recurrence = findRecurrenceById(recurrenceId);

        // Detecta se houve alteração na grade de datas/calendário
        boolean scheduleChanged = !recurrence.getFrequency().equals(requestDTO.frequency())
                || !recurrence.getStartDate().equals(requestDTO.startDate())
                || !Objects.equals(recurrence.getOccurrences(), requestDTO.occurrences());

        // Atualiza campos da entidade Recurrence
        recurrence.setAmount(requestDTO.amount());
        recurrence.setDescription(requestDTO.description());
        recurrence.setType(requestDTO.type());
        recurrence.setFrequency(requestDTO.frequency());
        recurrence.setStartDate(requestDTO.startDate());
        recurrence.setOccurrences(requestDTO.occurrences());

        Category category = null;
        if (requestDTO.category() != null) {
            category = categoryService.findByUser(requestDTO.category());
            recurrence.setCategory(category);
        } else {
            recurrence.setCategory(null);
        }

        recurrence.advanceNextExecutionDate();

        if (scheduleChanged) {
            // Caso 1: Calendário mudou (datas/frequência/parcelas alteradas).
            // Limpa transações futuras e regera a grade de parcelas dentro da janela de projeção.
            transactionService.deleteFutureTransactionsByRecurrence(recurrenceId, LocalDate.now());
            recurrence.getTransactions().removeIf(t -> !t.getTransactionDate().isBefore(LocalDate.now()));

            recurrencesRepository.save(recurrence);
            generateTransactions(recurrence);
        } else {
            // Caso 2: Apenas valor, descrição, tipo ou categoria mudou (mesmo calendário).
            // Faz UPDATE em lote direto nas transações existentes a partir de hoje (preserva os UUIDs e reduz I/O).
            transactionService.updateFutureTransactionsByRecurrence(
                    recurrenceId,
                    LocalDate.now(),
                    requestDTO.amount(),
                    requestDTO.description(),
                    requestDTO.type(),
                    category
            );

            // Sincroniza também a lista em memória da entidade
            for (Transaction t : recurrence.getTransactions()) {
                if (!t.getTransactionDate().isBefore(LocalDate.now())) {
                    t.setAmount(requestDTO.amount());
                    t.setDescription(requestDTO.description());
                    t.setType(requestDTO.type());
                    t.setCategory(category);
                }
            }

            recurrencesRepository.save(recurrence);
        }

        recurrencesRepository.flush();

        return recurrenceMapper.toDTO(recurrence);
    }

    @Transactional
    public void deleteRecurrence(UUID recurrenceId){

        Recurrence recurrence = findRecurrenceById(recurrenceId);

        recurrencesRepository.delete(recurrence);
    }

}

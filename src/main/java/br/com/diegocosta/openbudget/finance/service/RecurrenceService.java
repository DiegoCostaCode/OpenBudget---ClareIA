package br.com.diegocosta.openbudget.finance.service;

import br.com.diegocosta.openbudget.auth.model.User;
import br.com.diegocosta.openbudget.auth.service.AuthService;
import br.com.diegocosta.openbudget.finance.dto.recurrence.RecurrencePatchRequestDTO;
import br.com.diegocosta.openbudget.finance.dto.recurrence.RecurrenceRequestDTO;
import br.com.diegocosta.openbudget.finance.dto.recurrence.RecurrenceResponseDTO;
import br.com.diegocosta.openbudget.finance.dto.transaction.TransactionRequestDTO;
import br.com.diegocosta.openbudget.finance.mapper.RecurrenceMapper;
import br.com.diegocosta.openbudget.finance.model.Category;
import br.com.diegocosta.openbudget.finance.model.Recurrence;
import br.com.diegocosta.openbudget.finance.model.Transaction;
import br.com.diegocosta.openbudget.finance.model.enums.TransactionFrequency;
import br.com.diegocosta.openbudget.finance.repositories.RecurrencesRepository;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class RecurrenceService {

    @Value("${app.recurrence.projection-window-months}")
    private int projectionWindowMonths;

    private Clock clock = Clock.systemDefaultZone();

    private final RecurrencesRepository recurrencesRepository;
    private final RecurrenceMapper recurrenceMapper;
    private final TransactionService transactionService;
    private final CategoryService categoryService;
    private final AuthService authService;

    private void generateTransactions(Recurrence recurrence) {

        if (!recurrence.isActive()) {
            return;
        }

        LocalDate today = LocalDate.now(clock);
        LocalDate anchor = recurrence.getStartDate().isAfter(today) ? recurrence.getStartDate() : today;
        int windowMonths = projectionWindowMonths > 0 ? projectionWindowMonths : 12;
        LocalDate limit = anchor.plusMonths(windowMonths);

        if (recurrence.getEndDate() != null && recurrence.getEndDate().isBefore(limit)) {
            limit = recurrence.getEndDate();
        }

        String categoryName = Optional.ofNullable(recurrence.getCategory())
                .map(Category::getName)
                .orElse(CategoryService.DEFAULT_CATEGORY_NAME);

        long step = 0;
        while (recurrence.getOccurrences() == null || step < recurrence.getOccurrences()) {
            LocalDate current = recurrence.computeOccurrenceDate(step);
            if (current.isAfter(limit)) {
                break;
            }

            if (!current.isBefore(today)) {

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

            step++;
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

    public List<RecurrenceResponseDTO> findAllUserRecurrences() {

        User user = authService.getAutheticatedUser();

        List<Recurrence> recurrences = recurrencesRepository.findAllByUser_Id(user.getId());

        if (recurrences.isEmpty()) {
            return List.of();
        }

        return recurrences.stream()
                .map(recurrenceMapper::toDTO)
                .toList();
    }

    @Transactional
    public RecurrenceResponseDTO createRecurrence(RecurrenceRequestDTO requestDTO) {

        User user = authService.getAutheticatedUser();

        Recurrence recurrence = recurrenceMapper.toEntity(requestDTO);
        recurrence.setUser(user);
        recurrence.advanceNextExecutionDate();

        recurrencesRepository.save(recurrence);

        if (recurrence.isActive()) {
            generateTransactions(recurrence);
        }

        recurrencesRepository.flush();

        return recurrenceMapper.toDTO(recurrence);
    }

    @Transactional
    public RecurrenceResponseDTO updateRecurrence(UUID recurrenceId, RecurrenceRequestDTO requestDTO) {

        Recurrence recurrence = findRecurrenceById(recurrenceId);
        LocalDate today = LocalDate.now(clock);

        boolean wasActive = recurrence.isActive();
        TransactionFrequency resolvedFrequency = requestDTO.frequency() != null
                ? requestDTO.frequency()
                : (recurrence.getFrequency() != null ? recurrence.getFrequency() : TransactionFrequency.MONTHLY);
        LocalDate resolvedStartDate = requestDTO.startDate() != null
                ? requestDTO.startDate()
                : (requestDTO.dayOfMonth() != null
                        ? RecurrenceMapper.resolveStartDate(null, requestDTO.dayOfMonth(), today)
                        : recurrence.getStartDate());
        int resolvedDayOfMonth = requestDTO.dayOfMonth() != null
                ? requestDTO.dayOfMonth()
                : resolvedStartDate.getDayOfMonth();
        boolean resolvedActive = requestDTO.active() != null ? requestDTO.active() : recurrence.isActive();

        boolean scheduleChanged = !Objects.equals(recurrence.getFrequency(), resolvedFrequency)
                || !Objects.equals(recurrence.getStartDate(), resolvedStartDate)
                || !Objects.equals(recurrence.getOccurrences(), requestDTO.occurrences())
                || recurrence.getEffectiveDayOfMonth() != resolvedDayOfMonth;

        recurrence.setAmount(requestDTO.amount());
        recurrence.setDescription(requestDTO.description());
        recurrence.setType(requestDTO.type());
        recurrence.setFrequency(resolvedFrequency);
        recurrence.setStartDate(resolvedStartDate);
        recurrence.setOccurrences(requestDTO.occurrences());
        recurrence.setDayOfMonth(resolvedDayOfMonth);
        recurrence.setTag(RecurrenceMapper.normalizeAndValidateTag(requestDTO.tag()));
        recurrence.setActive(resolvedActive);

        Category category = categoryService.findOrCreateByUser(requestDTO.category());
        recurrence.setCategory(category);

        recurrence.advanceNextExecutionDate();

        synchronizeMaterializedTransactions(recurrence, wasActive, scheduleChanged, today);

        return recurrenceMapper.toDTO(recurrence);
    }

    @Transactional
    public RecurrenceResponseDTO patchRecurrence(UUID recurrenceId, RecurrencePatchRequestDTO patchDTO) {

        Recurrence recurrence = findRecurrenceById(recurrenceId);
        LocalDate today = LocalDate.now(clock);

        boolean wasActive = recurrence.isActive();
        TransactionFrequency previousFrequency = recurrence.getFrequency();
        LocalDate previousStartDate = recurrence.getStartDate();
        Long previousOccurrences = recurrence.getOccurrences();
        int previousDayOfMonth = recurrence.getEffectiveDayOfMonth();

        if (patchDTO.amount() != null) {
            recurrence.setAmount(patchDTO.amount());
        }

        if (patchDTO.description() != null) {
            if (patchDTO.description().isBlank()) {
                throw new IllegalArgumentException("Description must not be blank");
            }
            recurrence.setDescription(patchDTO.description().trim());
        }

        if (patchDTO.type() != null) {
            recurrence.setType(patchDTO.type());
        }

        if (patchDTO.frequency() != null) {
            recurrence.setFrequency(patchDTO.frequency());
        }

        if (patchDTO.occurrences() != null) {
            recurrence.setOccurrences(patchDTO.occurrences());
        }

        if (patchDTO.startDate() != null) {
            recurrence.setStartDate(patchDTO.startDate());
            if (patchDTO.dayOfMonth() == null) {
                recurrence.setDayOfMonth(patchDTO.startDate().getDayOfMonth());
            }
        }

        if (patchDTO.dayOfMonth() != null) {
            recurrence.setDayOfMonth(patchDTO.dayOfMonth());
            if (patchDTO.startDate() == null && recurrence.getStartDate() != null) {
                YearMonth ym = YearMonth.from(recurrence.getStartDate());
                recurrence.setStartDate(ym.atDay(Math.min(patchDTO.dayOfMonth(), ym.lengthOfMonth())));
            }
        }

        if (patchDTO.category() != null) {
            Category category = categoryService.findOrCreateByUser(patchDTO.category());
            recurrence.setCategory(category);
        } else if (recurrence.getCategory() == null) {
            recurrence.setCategory(categoryService.findOrCreateByUser(null));
        }

        if (patchDTO.tag() != null) {
            recurrence.setTag(RecurrenceMapper.normalizeAndValidateTag(patchDTO.tag()));
        }

        if (patchDTO.active() != null) {
            recurrence.setActive(patchDTO.active());
        }

        boolean scheduleChanged = !Objects.equals(previousFrequency, recurrence.getFrequency())
                || !Objects.equals(previousStartDate, recurrence.getStartDate())
                || !Objects.equals(previousOccurrences, recurrence.getOccurrences())
                || previousDayOfMonth != recurrence.getEffectiveDayOfMonth();

        recurrence.advanceNextExecutionDate();

        synchronizeMaterializedTransactions(recurrence, wasActive, scheduleChanged, today);

        return recurrenceMapper.toDTO(recurrence);
    }

    private void synchronizeMaterializedTransactions(
            Recurrence recurrence,
            boolean wasActive,
            boolean scheduleChanged,
            LocalDate today
    ) {
        UUID recurrenceId = recurrence.getId();

        if (!recurrence.isActive()) {
            transactionService.deleteFutureTransactionsByRecurrence(recurrenceId, today);
            recurrence.getTransactions().removeIf(t -> !t.getTransactionDate().isBefore(today));
            recurrencesRepository.save(recurrence);
            recurrencesRepository.flush();
            return;
        }

        if (!wasActive || scheduleChanged) {
            transactionService.deleteFutureTransactionsByRecurrence(recurrenceId, today);
            recurrence.getTransactions().removeIf(t -> !t.getTransactionDate().isBefore(today));
            recurrencesRepository.save(recurrence);
            generateTransactions(recurrence);
        } else {
            transactionService.updateFutureTransactionsByRecurrence(
                    recurrenceId,
                    today,
                    recurrence.getAmount(),
                    recurrence.getDescription(),
                    recurrence.getType(),
                    recurrence.getCategory()
            );

            for (Transaction t : recurrence.getTransactions()) {
                if (!t.getTransactionDate().isBefore(today)) {
                    t.setAmount(recurrence.getAmount());
                    t.setDescription(recurrence.getDescription());
                    t.setType(recurrence.getType());
                    t.setCategory(recurrence.getCategory());
                }
            }

            recurrencesRepository.save(recurrence);
        }

        recurrencesRepository.flush();
    }

    @Transactional
    public void deleteRecurrence(UUID recurrenceId) {

        Recurrence recurrence = findRecurrenceById(recurrenceId);

        recurrencesRepository.delete(recurrence);
    }
}

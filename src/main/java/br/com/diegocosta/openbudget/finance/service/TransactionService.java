package br.com.diegocosta.openbudget.finance.service;

import br.com.diegocosta.openbudget.auth.model.User;
import br.com.diegocosta.openbudget.auth.service.AuthService;
import br.com.diegocosta.openbudget.finance.dto.transaction.TransactionPatchRequestDTO;
import br.com.diegocosta.openbudget.finance.dto.transaction.TransactionRequestDTO;
import br.com.diegocosta.openbudget.finance.dto.transaction.TransactionResponseDTO;
import br.com.diegocosta.openbudget.finance.dto.transaction.projection.CategoryBreakdownDTO;
import br.com.diegocosta.openbudget.finance.dto.transaction.projection.DailyBalanceResponseDTO;
import br.com.diegocosta.openbudget.finance.dto.transaction.projection.MonthlyProjectionResponseDTO;
import br.com.diegocosta.openbudget.finance.dto.transaction.projection.ProjectionSummaryDTO;
import br.com.diegocosta.openbudget.finance.dto.transaction.projection.UpcomingExpenseDTO;
import br.com.diegocosta.openbudget.finance.mapper.TransactionMapper;
import br.com.diegocosta.openbudget.finance.model.Category;
import br.com.diegocosta.openbudget.finance.model.Recurrence;
import br.com.diegocosta.openbudget.finance.model.Transaction;
import br.com.diegocosta.openbudget.finance.model.enums.FinancialHealthStatus;
import br.com.diegocosta.openbudget.finance.model.enums.TransactionType;
import br.com.diegocosta.openbudget.finance.repositories.RecurrencesRepository;
import br.com.diegocosta.openbudget.finance.repositories.TransactionRepository;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class TransactionService {

    private static final int DEFAULT_PROJECTION_DAYS = 30;
    private static final int ROLLING_PAST_DAYS = 5;
    private static final long MAX_RANGE_DAYS = 366;

    @Value("${app.recurrence.projection-window-months}")
    private int projectionWindowMonths;

    @Value("${app.budget.default-savings-target-percentage:30.00}")
    private BigDecimal defaultSavingsTargetPercentage;

    private Clock clock = Clock.systemDefaultZone();

    private final TransactionRepository transactionRepository;
    private final RecurrencesRepository recurrencesRepository;
    private final CategoryService categoryService;
    private final TransactionMapper transactionMapper;
    private final AuthService authService;

    public TransactionResponseDTO createTransaction(TransactionRequestDTO transactionRequestDTO) {

        User user = authService.getAutheticatedUser();
        Recurrence recurrence = null;

        if (transactionRequestDTO.recurrence() != null) {
            recurrence = recurrencesRepository.findByIdAndUser_Id(transactionRequestDTO.recurrence(), user.getId()).orElseThrow(
                    () -> new EntityNotFoundException("Recurrence record not found")
            );
        }

        Transaction transaction = transactionMapper.toEntity(transactionRequestDTO);

        transaction.setRecurrence(recurrence);
        transaction.setUser(user);

        transactionRepository.save(transaction);

        return transactionMapper.toDTO(transaction);
    }

    public TransactionResponseDTO updateTransaction(UUID transactionId, TransactionRequestDTO transactionRequestDTO) {

        User user = authService.getAutheticatedUser();

        Transaction transaction = transactionRepository.findByIdAndUser_Id(transactionId, user.getId()).orElseThrow(
                () -> new EntityNotFoundException("Transaction not found")
        );

        transaction.setAmount(transactionRequestDTO.amount());
        transaction.setDescription(transactionRequestDTO.description());
        transaction.setType(transactionRequestDTO.type());
        transaction.setTransactionDate(transactionRequestDTO.transactionDate());

        Category category = categoryService.findOrCreateByUser(transactionRequestDTO.category());
        transaction.setCategory(category);

        if (transactionRequestDTO.recurrence() != null) {
            Recurrence recurrence = recurrencesRepository.findByIdAndUser_Id(transactionRequestDTO.recurrence(), user.getId()).orElseThrow(
                    () -> new EntityNotFoundException("Recurrence record not found")
            );
            transaction.setRecurrence(recurrence);
        }

        return transactionMapper.toDTO(transactionRepository.save(transaction));
    }

    public TransactionResponseDTO patchTransaction(UUID transactionId, TransactionPatchRequestDTO patchDTO) {

        User user = authService.getAutheticatedUser();

        Transaction transaction = transactionRepository.findByIdAndUser_Id(transactionId, user.getId()).orElseThrow(
                () -> new EntityNotFoundException("Transaction not found")
        );

        if (patchDTO.amount() != null) {
            transaction.setAmount(patchDTO.amount());
        }

        if (patchDTO.description() != null) {
            if (patchDTO.description().isBlank()) {
                throw new IllegalArgumentException("Description must not be blank");
            }
            transaction.setDescription(patchDTO.description().trim());
        }

        if (patchDTO.type() != null) {
            transaction.setType(patchDTO.type());
        }

        if (patchDTO.transactionDate() != null) {
            transaction.setTransactionDate(patchDTO.transactionDate());
        }

        if (patchDTO.category() != null) {
            Category category = categoryService.findOrCreateByUser(patchDTO.category());
            transaction.setCategory(category);
        } else if (transaction.getCategory() == null) {
            transaction.setCategory(categoryService.findOrCreateByUser(null));
        }

        if (patchDTO.recurrence() != null) {
            Recurrence recurrence = recurrencesRepository.findByIdAndUser_Id(patchDTO.recurrence(), user.getId()).orElseThrow(
                    () -> new EntityNotFoundException("Recurrence record not found")
            );
            transaction.setRecurrence(recurrence);
        }

        return transactionMapper.toDTO(transactionRepository.save(transaction));
    }

    public List<TransactionResponseDTO> findUsersTransactions() {

        User user = authService.getAutheticatedUser();

        return transactionRepository.findByUser_Id(user.getId())
                .stream()
                .map(transactionMapper::toDTO)
                .toList();
    }

    private Transaction findTransactionById(UUID transactionId) {

        User user = authService.getAutheticatedUser();

        return transactionRepository.findByIdAndUser_Id(transactionId, user.getId()).orElseThrow(
                () -> new EntityNotFoundException("Transaction not found")
        );
    }

    public void deleteTransaction(UUID transactionId) {

        Transaction transaction = findTransactionById(transactionId);

        transactionRepository.delete(transaction);
    }

    public Transaction existsByRecurrenceAndTransactionDate(UUID recurrenceId, LocalDate transactionDate) {
        return transactionRepository.findByRecurrence_IdAndTransactionDate(
                recurrenceId,
                transactionDate
        ).orElse(null);
    }

    public void deleteFutureTransactionsByRecurrence(UUID recurrenceId, LocalDate fromDate) {
        transactionRepository.deleteByRecurrence_IdAndTransactionDateGreaterThanEqual(recurrenceId, fromDate);
    }

    public void updateFutureTransactionsByRecurrence(UUID recurrenceId, LocalDate fromDate, BigDecimal amount, String description, TransactionType type, Category category) {
        List<Transaction> futureTransactions = transactionRepository.findByRecurrence_IdAndTransactionDateGreaterThanEqual(recurrenceId, fromDate);

        for (Transaction t : futureTransactions) {
            t.setAmount(amount);
            t.setDescription(description);
            t.setType(type);
            t.setCategory(category);
        }

        transactionRepository.saveAll(futureTransactions);
    }

    public MonthlyProjectionResponseDTO generateProjection() {
        return generateProjection(DEFAULT_PROJECTION_DAYS, null, null);
    }

    public MonthlyProjectionResponseDTO generateProjection(int days) {
        return generateProjection(days, null, null);
    }

    public MonthlyProjectionResponseDTO generateProjection(Integer days, LocalDate startDate, LocalDate endDate) {

        User user = authService.getAutheticatedUser();
        LocalDate today = LocalDate.now(clock);

        boolean isCustomPeriod;
        LocalDate windowStart;
        LocalDate windowEnd;
        LocalDate periodStartDate;
        LocalDate periodEndDate;

        if (startDate != null || endDate != null) {
            if (startDate == null || endDate == null) {
                throw new IllegalArgumentException("Both startDate and endDate must be provided together");
            }
            if (endDate.isBefore(startDate)) {
                throw new IllegalArgumentException("endDate must be on or after startDate");
            }
            if (ChronoUnit.DAYS.between(startDate, endDate) > MAX_RANGE_DAYS) {
                throw new IllegalArgumentException("Date range must not exceed 366 days");
            }

            isCustomPeriod = true;
            windowStart = startDate;
            windowEnd = endDate;
            periodStartDate = startDate;
            periodEndDate = endDate;
        } else {
            int safeDays = (days == null || days <= 0) ? DEFAULT_PROJECTION_DAYS : days;
            if (safeDays > MAX_RANGE_DAYS) {
                throw new IllegalArgumentException("Projection horizon days must not exceed 366");
            }

            isCustomPeriod = false;
            windowStart = today.minusDays(ROLLING_PAST_DAYS);
            windowEnd = today.plusDays(safeDays);
            periodStartDate = today;
            periodEndDate = today.plusDays(safeDays);
        }

        LocalDate currentMonthStart = today.with(TemporalAdjusters.firstDayOfMonth());
        LocalDate currentMonthEnd = today.with(TemporalAdjusters.lastDayOfMonth());
        LocalDate windowMonthStart = windowStart.with(TemporalAdjusters.firstDayOfMonth());
        LocalDate simulationStart = windowMonthStart.isBefore(currentMonthStart) ? windowMonthStart : currentMonthStart;
        LocalDate simulationEnd = maxDate(windowEnd, today, currentMonthEnd);

        List<Transaction> persistedTransactions = transactionRepository
                .findByUser_IdAndTransactionDateBetweenOrderByTransactionDateAsc(user.getId(), simulationStart, simulationEnd);
        if (persistedTransactions == null) {
            persistedTransactions = List.of();
        }

        List<Transaction> activeSimulationTransactions = new ArrayList<>();
        Set<RecurrenceDateKey> materializedKeys = new HashSet<>();

        for (Transaction t : persistedTransactions) {
            Recurrence rec = t.getRecurrence();
            if (rec != null && !rec.isActive() && !t.getTransactionDate().isBefore(today)) {
                continue;
            }
            activeSimulationTransactions.add(t);
            if (rec != null && rec.getId() != null) {
                materializedKeys.add(new RecurrenceDateKey(rec.getId(), t.getTransactionDate()));
            }
        }

        List<Recurrence> activeRecurrences = recurrencesRepository.findAllByUser_IdAndActiveTrue(user.getId());
        if (activeRecurrences != null) {
            for (Recurrence recurrence : activeRecurrences) {
                if (!recurrence.isActive() || recurrence.getStartDate() == null) {
                    continue;
                }
                expandActiveRecurrence(recurrence, user, today, simulationEnd, materializedKeys, activeSimulationTransactions);
            }
        }

        activeSimulationTransactions.sort(Comparator.comparing(Transaction::getTransactionDate));

        BigDecimal todayBalance = BigDecimal.ZERO;
        BigDecimal runningBalance = BigDecimal.ZERO;

        for (Transaction t : activeSimulationTransactions) {
            LocalDate txDate = t.getTransactionDate();
            if (!txDate.isBefore(currentMonthStart) && !txDate.isAfter(today)) {
                todayBalance = applySignedAmount(todayBalance, t);
            }
            if (!txDate.isBefore(windowMonthStart) && txDate.isBefore(windowStart)) {
                runningBalance = applySignedAmount(runningBalance, t);
            }
        }

        Map<LocalDate, List<Transaction>> transactionsByDay = activeSimulationTransactions.stream()
                .filter(t -> !t.getTransactionDate().isBefore(windowStart) && !t.getTransactionDate().isAfter(windowEnd))
                .collect(Collectors.groupingBy(Transaction::getTransactionDate));

        List<DailyBalanceResponseDTO> daysList = new ArrayList<>();
        BigDecimal minBalance = null;
        LocalDate minBalanceDate = null;

        for (LocalDate date = windowStart; !date.isAfter(windowEnd); date = date.plusDays(1)) {
            if (date.getDayOfMonth() == 1) {
                runningBalance = BigDecimal.ZERO;
            }

            List<Transaction> dayTransactions = transactionsByDay.getOrDefault(date, List.of());

            for (Transaction t : dayTransactions) {
                runningBalance = applySignedAmount(runningBalance, t);
            }

            BigDecimal scaledBalance = runningBalance.setScale(2, RoundingMode.HALF_UP);

            if (!date.isBefore(periodStartDate) && !date.isAfter(periodEndDate)) {
                if (minBalance == null || scaledBalance.compareTo(minBalance) < 0) {
                    minBalance = scaledBalance;
                    minBalanceDate = date;
                }
            }

            List<TransactionResponseDTO> transactionResponses = dayTransactions.stream()
                    .map(transactionMapper::toDTO)
                    .toList();

            daysList.add(new DailyBalanceResponseDTO(
                    date,
                    scaledBalance,
                    transactionResponses
            ));
        }

        ProjectionSummaryDTO summary = calculateProjectionSummary(
                user,
                today,
                activeSimulationTransactions,
                periodStartDate,
                periodEndDate,
                isCustomPeriod,
                todayBalance.setScale(2, RoundingMode.HALF_UP),
                minBalance != null ? minBalance : runningBalance.setScale(2, RoundingMode.HALF_UP),
                minBalanceDate != null ? minBalanceDate : periodStartDate
        );

        return new MonthlyProjectionResponseDTO(summary, daysList);
    }

    private void expandActiveRecurrence(
            Recurrence recurrence,
            User user,
            LocalDate today,
            LocalDate simulationEnd,
            Set<RecurrenceDateKey> materializedKeys,
            List<Transaction> target
    ) {
        long step = 0;
        while (recurrence.getOccurrences() == null || step < recurrence.getOccurrences()) {
            LocalDate occDate = recurrence.computeOccurrenceDate(step);
            if (occDate.isAfter(simulationEnd)) {
                break;
            }

            if (!occDate.isBefore(today)) {
                RecurrenceDateKey key = recurrence.getId() != null
                        ? new RecurrenceDateKey(recurrence.getId(), occDate)
                        : null;

                if (key == null || !materializedKeys.contains(key)) {
                    Transaction projected = new Transaction();
                    projected.setAmount(recurrence.getAmount());
                    projected.setDescription(recurrence.getDescription());
                    projected.setType(recurrence.getType());
                    projected.setTransactionDate(occDate);
                    projected.setCategory(recurrence.getCategory());
                    projected.setRecurrence(recurrence);
                    projected.setUser(user);
                    target.add(projected);

                    if (key != null) {
                        materializedKeys.add(key);
                    }
                }
            }

            step++;
        }
    }

    private BigDecimal applySignedAmount(BigDecimal balance, Transaction t) {
        return t.getType() == TransactionType.EXPENSE
                ? balance.subtract(t.getAmount())
                : balance.add(t.getAmount());
    }

    private LocalDate maxDate(LocalDate a, LocalDate b, LocalDate c) {
        LocalDate max = a.isAfter(b) ? a : b;
        return max.isAfter(c) ? max : c;
    }

    private ProjectionSummaryDTO calculateProjectionSummary(
            User user,
            LocalDate today,
            List<Transaction> allTransactions,
            LocalDate periodStartDate,
            LocalDate periodEndDate,
            boolean isCustomPeriod,
            BigDecimal todayBalance,
            BigDecimal minBalance,
            LocalDate minBalanceDate
    ) {
        LocalDate monthStart = today.with(TemporalAdjusters.firstDayOfMonth());
        LocalDate monthEnd = today.with(TemporalAdjusters.lastDayOfMonth());

        int daysRemainingInMonth = monthEnd.getDayOfMonth() - today.getDayOfMonth() + 1;

        List<Transaction> currentMonthTransactions = allTransactions.stream()
                .filter(t -> !t.getTransactionDate().isBefore(monthStart) && !t.getTransactionDate().isAfter(monthEnd))
                .toList();

        BigDecimal totalMonthlyIncome = currentMonthTransactions.stream()
                .filter(t -> t.getType() == TransactionType.INCOME)
                .map(Transaction::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal totalMonthlyExpense = currentMonthTransactions.stream()
                .filter(t -> t.getType() == TransactionType.EXPENSE)
                .map(Transaction::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal spentToday = currentMonthTransactions.stream()
                .filter(t -> t.getType() == TransactionType.EXPENSE && t.getTransactionDate().isEqual(today))
                .map(Transaction::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal effectiveTargetPercentage = user.getSavingsTargetPercentage() != null
                ? user.getSavingsTargetPercentage()
                : (defaultSavingsTargetPercentage != null ? defaultSavingsTargetPercentage : new BigDecimal("30.00"));

        BigDecimal targetSavingsAmount = totalMonthlyIncome.compareTo(BigDecimal.ZERO) > 0
                ? totalMonthlyIncome.multiply(effectiveTargetPercentage).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        BigDecimal projectedEndBalance = totalMonthlyIncome.subtract(totalMonthlyExpense);

        BigDecimal projectedSavingsPercentage = totalMonthlyIncome.compareTo(BigDecimal.ZERO) > 0
                ? projectedEndBalance.multiply(BigDecimal.valueOf(100)).divide(totalMonthlyIncome, 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        BigDecimal discretionaryPoolRemaining = projectedEndBalance.subtract(targetSavingsAmount);

        BigDecimal safeDailyAllowance;
        BigDecimal remainingToday;

        BigDecimal poolWithToday = discretionaryPoolRemaining.add(spentToday);
        if (poolWithToday.compareTo(BigDecimal.ZERO) <= 0) {
            safeDailyAllowance = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            remainingToday = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        } else {
            safeDailyAllowance = poolWithToday.divide(BigDecimal.valueOf(daysRemainingInMonth), 2, RoundingMode.HALF_UP);
            remainingToday = safeDailyAllowance.subtract(spentToday).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
        }

        FinancialHealthStatus healthStatus;
        if (projectedEndBalance.compareTo(BigDecimal.ZERO) < 0) {
            healthStatus = FinancialHealthStatus.CRITICAL;
        } else if (projectedEndBalance.compareTo(targetSavingsAmount) < 0) {
            healthStatus = FinancialHealthStatus.WARNING;
        } else {
            healthStatus = FinancialHealthStatus.HEALTHY;
        }

        List<Transaction> periodTransactions = allTransactions.stream()
                .filter(t -> !t.getTransactionDate().isBefore(periodStartDate) && !t.getTransactionDate().isAfter(periodEndDate))
                .toList();

        BigDecimal periodInflow = periodTransactions.stream()
                .filter(t -> t.getType() == TransactionType.INCOME)
                .map(Transaction::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal periodOutflow = periodTransactions.stream()
                .filter(t -> t.getType() == TransactionType.EXPENSE)
                .map(Transaction::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        List<CategoryBreakdownDTO> categories = buildCategoryBreakdown(periodTransactions, periodOutflow);
        List<UpcomingExpenseDTO> upcoming = buildUpcomingExpenses(periodTransactions, today);

        return new ProjectionSummaryDTO(
                totalMonthlyIncome.setScale(2, RoundingMode.HALF_UP),
                effectiveTargetPercentage.setScale(2, RoundingMode.HALF_UP),
                targetSavingsAmount,
                projectedEndBalance.setScale(2, RoundingMode.HALF_UP),
                projectedSavingsPercentage,
                discretionaryPoolRemaining.setScale(2, RoundingMode.HALF_UP),
                daysRemainingInMonth,
                safeDailyAllowance,
                spentToday.setScale(2, RoundingMode.HALF_UP),
                remainingToday,
                healthStatus,
                periodStartDate,
                periodEndDate,
                isCustomPeriod,
                todayBalance,
                periodInflow,
                periodOutflow,
                minBalance,
                minBalanceDate,
                categories,
                upcoming
        );
    }

    private List<CategoryBreakdownDTO> buildCategoryBreakdown(List<Transaction> periodTransactions, BigDecimal periodOutflow) {
        Map<String, BigDecimal> totalsByCategory = new HashMap<>();

        for (Transaction t : periodTransactions) {
            if (t.getType() != TransactionType.EXPENSE) {
                continue;
            }
            String categoryName = resolveCategoryName(t);
            totalsByCategory.merge(categoryName, t.getAmount(), BigDecimal::add);
        }

        return totalsByCategory.entrySet().stream()
                .map(entry -> {
                    BigDecimal total = entry.getValue().setScale(2, RoundingMode.HALF_UP);
                    BigDecimal pct = periodOutflow.compareTo(BigDecimal.ZERO) > 0
                            ? total.multiply(BigDecimal.valueOf(100)).divide(periodOutflow, 2, RoundingMode.HALF_UP)
                            : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
                    return new CategoryBreakdownDTO(entry.getKey(), total, pct);
                })
                .sorted(Comparator.comparing(CategoryBreakdownDTO::total).reversed()
                        .thenComparing(CategoryBreakdownDTO::name))
                .toList();
    }

    private List<UpcomingExpenseDTO> buildUpcomingExpenses(List<Transaction> periodTransactions, LocalDate today) {
        return periodTransactions.stream()
                .filter(t -> t.getType() == TransactionType.EXPENSE && t.getTransactionDate().isAfter(today))
                .sorted(Comparator.comparing(Transaction::getTransactionDate)
                        .thenComparing(t -> t.getDescription() != null ? t.getDescription() : ""))
                .map(t -> {
                    Recurrence rec = t.getRecurrence();
                    UUID recurrenceId = rec != null ? rec.getId() : null;
                    String tag = rec != null
                            ? (rec.getTag() != null && !rec.getTag().isBlank() ? rec.getTag() : "Recorrente")
                            : null;
                    return new UpcomingExpenseDTO(
                            t.getId(),
                            recurrenceId,
                            t.getDescription(),
                            t.getAmount().setScale(2, RoundingMode.HALF_UP),
                            t.getTransactionDate(),
                            ChronoUnit.DAYS.between(today, t.getTransactionDate()),
                            resolveCategoryName(t),
                            tag
                    );
                })
                .toList();
    }

    private String resolveCategoryName(Transaction t) {
        if (t.getCategory() != null && t.getCategory().getName() != null && !t.getCategory().getName().isBlank()) {
            return t.getCategory().getName();
        }
        return CategoryService.DEFAULT_CATEGORY_NAME;
    }

    private record RecurrenceDateKey(UUID recurrenceId, LocalDate date) {
    }
}

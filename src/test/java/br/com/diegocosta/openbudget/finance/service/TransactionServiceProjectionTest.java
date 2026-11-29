package br.com.diegocosta.openbudget.finance.service;

import br.com.diegocosta.openbudget.auth.model.User;
import br.com.diegocosta.openbudget.auth.service.AuthService;
import br.com.diegocosta.openbudget.finance.dto.category.CategoryResponseDTO;
import br.com.diegocosta.openbudget.finance.dto.transaction.TransactionResponseDTO;
import br.com.diegocosta.openbudget.finance.dto.transaction.projection.DailyBalanceResponseDTO;
import br.com.diegocosta.openbudget.finance.dto.transaction.projection.MonthlyProjectionResponseDTO;
import br.com.diegocosta.openbudget.finance.dto.transaction.projection.ProjectionSummaryDTO;
import br.com.diegocosta.openbudget.finance.mapper.CategoryMapper;
import br.com.diegocosta.openbudget.finance.mapper.TransactionMapper;
import br.com.diegocosta.openbudget.finance.model.Category;
import br.com.diegocosta.openbudget.finance.model.Recurrence;
import br.com.diegocosta.openbudget.finance.model.Transaction;
import br.com.diegocosta.openbudget.finance.model.enums.FinancialHealthStatus;
import br.com.diegocosta.openbudget.finance.model.enums.TransactionFrequency;
import br.com.diegocosta.openbudget.finance.model.enums.TransactionType;
import br.com.diegocosta.openbudget.finance.repositories.RecurrencesRepository;
import br.com.diegocosta.openbudget.finance.repositories.TransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TransactionServiceProjectionTest {

    private static final LocalDate FIXED_TODAY = LocalDate.of(2026, 10, 15);
    private static final Clock FIXED_CLOCK = Clock.fixed(
            FIXED_TODAY.atStartOfDay().toInstant(ZoneOffset.UTC),
            ZoneOffset.UTC
    );

    @Mock
    private TransactionRepository transactionRepository;

    @Mock
    private RecurrencesRepository recurrencesRepository;

    @Mock
    private CategoryService categoryService;

    @Mock
    private AuthService authService;

    private TransactionMapper transactionMapper;
    private TransactionService transactionService;

    private User user;
    private UUID userId;

    @BeforeEach
    void setUp() {
        transactionMapper = new TransactionMapper(new CategoryMapper(), categoryService);
        transactionService = new TransactionService(
                transactionRepository,
                recurrencesRepository,
                categoryService,
                transactionMapper,
                authService
        );

        userId = UUID.randomUUID();
        user = new User();
        user.setName("Diego");
        user.setEmail("diego@example.com");
        ReflectionTestUtils.setField(user, "id", userId);
        ReflectionTestUtils.setField(user, "createdAt", LocalDateTime.of(2026, 8, 1, 10, 0));

        ReflectionTestUtils.setField(transactionService, "defaultSavingsTargetPercentage", new BigDecimal("30.00"));
        ReflectionTestUtils.setField(transactionService, "projectionWindowMonths", 12);
        ReflectionTestUtils.setField(transactionService, "clock", FIXED_CLOCK);

        when(authService.getAutheticatedUser()).thenReturn(user);
        lenient().when(recurrencesRepository.findAllByUser_IdAndActiveTrue(userId)).thenReturn(List.of());
    }

    private Category createCategory(String name) {
        Category c = new Category();
        c.setName(name);
        c.setUser(user);
        ReflectionTestUtils.setField(c, "id", UUID.randomUUID());
        return c;
    }

    private Transaction createTransaction(BigDecimal amount, TransactionType type, LocalDate date, String description, Category category, Recurrence recurrence) {
        Transaction t = new Transaction();
        ReflectionTestUtils.setField(t, "id", UUID.randomUUID());
        t.setAmount(amount);
        t.setDescription(description);
        t.setType(type);
        t.setTransactionDate(date);
        t.setCategory(category);
        t.setRecurrence(recurrence);
        t.setUser(user);
        return t;
    }

    private Transaction createTransaction(BigDecimal amount, TransactionType type, LocalDate date) {
        return createTransaction(amount, type, date, "Entry", null, null);
    }

    private void stubTransactions(List<Transaction> allTransactions) {
        when(transactionRepository.findByUser_IdAndTransactionDateBetweenOrderByTransactionDateAsc(
                eq(userId), any(LocalDate.class), any(LocalDate.class)
        )).thenAnswer(invocation -> {
            LocalDate start = invocation.getArgument(1);
            LocalDate end = invocation.getArgument(2);
            return allTransactions.stream()
                    .filter(t -> !t.getTransactionDate().isBefore(start) && !t.getTransactionDate().isAfter(end))
                    .toList();
        });
    }

    @Test
    @DisplayName("When user has no income registered and has expenses, status is CRITICAL and daily allowance is 0")
    void shouldReturnCriticalAndZeroAllowanceWhenNoIncomeAndHasExpenses() {
        stubTransactions(List.of(
                createTransaction(new BigDecimal("2000.00"), TransactionType.EXPENSE, FIXED_TODAY.plusDays(5))
        ));

        MonthlyProjectionResponseDTO projection = transactionService.generateProjection(30);

        assertNotNull(projection);
        ProjectionSummaryDTO summary = projection.summary();
        assertNotNull(summary);

        assertEquals(0, summary.totalMonthlyIncome().compareTo(BigDecimal.ZERO));
        assertEquals(FinancialHealthStatus.CRITICAL, summary.healthStatus());
        assertEquals(0, summary.safeDailyAllowance().compareTo(BigDecimal.ZERO));
        assertEquals(0, summary.remainingToday().compareTo(BigDecimal.ZERO));
        assertFalse(summary.isCustomPeriod());
        assertEquals(FIXED_TODAY, summary.periodStartDate());
        assertEquals(FIXED_TODAY.plusDays(30), summary.periodEndDate());
    }

    @Test
    @DisplayName("When user configures 50% target and income is healthy, status is HEALTHY and safe daily allowance is correctly computed")
    void shouldReturnHealthyAndCorrectAllowanceWith50PercentTarget() {
        user.setSavingsTargetPercentage(new BigDecimal("50.00"));

        // FIXED_TODAY = 2026-10-15 -> Oct has 31 days -> 31 - 15 + 1 = 17 days remaining
        int daysRemaining = 17;

        stubTransactions(List.of(
                // Previous month transaction must NOT contaminate current month's todayBalance
                createTransaction(new BigDecimal("5000.00"), TransactionType.INCOME, LocalDate.of(2026, 9, 10)),
                createTransaction(new BigDecimal("10000.00"), TransactionType.INCOME, LocalDate.of(2026, 10, 1)),
                createTransaction(new BigDecimal("2000.00"), TransactionType.EXPENSE, FIXED_TODAY.plusDays(2)),
                createTransaction(new BigDecimal("50.00"), TransactionType.EXPENSE, FIXED_TODAY)
        ));

        MonthlyProjectionResponseDTO projection = transactionService.generateProjection(30);
        ProjectionSummaryDTO summary = projection.summary();

        assertEquals(new BigDecimal("50.00"), summary.targetSavingsPercentage());
        assertEquals(0, summary.totalMonthlyIncome().compareTo(new BigDecimal("10000.00")));
        assertEquals(0, summary.targetSavingsAmount().compareTo(new BigDecimal("5000.00")));
        assertEquals(0, summary.projectedEndBalance().compareTo(new BigDecimal("7950.00")));
        assertEquals(FinancialHealthStatus.HEALTHY, summary.healthStatus());
        assertEquals(0, summary.discretionaryPoolRemaining().compareTo(new BigDecimal("2950.00")));

        BigDecimal expectedDaily = new BigDecimal("3000.00").divide(BigDecimal.valueOf(daysRemaining), 2, RoundingMode.HALF_UP);
        assertEquals(expectedDaily, summary.safeDailyAllowance());
        assertEquals(0, summary.spentToday().compareTo(new BigDecimal("50.00")));
        // todayBalance reflects ONLY current month (10000 - 50 = 9950), matching days[today].balance
        assertEquals(new BigDecimal("9950.00"), summary.todayBalance());
        assertEquals(new BigDecimal("9950.00"), findDay(projection, FIXED_TODAY).balance());
        // Last day of current month matches projectedEndBalance
        assertEquals(new BigDecimal("7950.00"), findDay(projection, LocalDate.of(2026, 10, 31)).balance());
    }

    @Test
    @DisplayName("When month-end balance is positive but lower than savings target, status is WARNING")
    void shouldReturnWarningWhenBalancePositiveButUnderTarget() {
        stubTransactions(List.of(
                createTransaction(new BigDecimal("10000.00"), TransactionType.INCOME, LocalDate.of(2026, 10, 1)),
                createTransaction(new BigDecimal("8000.00"), TransactionType.EXPENSE, FIXED_TODAY.plusDays(3))
        ));

        MonthlyProjectionResponseDTO projection = transactionService.generateProjection(30);
        ProjectionSummaryDTO summary = projection.summary();

        assertEquals(FinancialHealthStatus.WARNING, summary.healthStatus());
        assertEquals(0, summary.projectedEndBalance().compareTo(new BigDecimal("2000.00")));
        assertTrue(summary.discretionaryPoolRemaining().compareTo(BigDecimal.ZERO) < 0);
        assertEquals(0, summary.safeDailyAllowance().compareTo(BigDecimal.ZERO));
    }

    @Test
    @DisplayName("Balance resets to 0.00 on month rollover and stays consistent to the centavo between days=30, days=90, full-month CUSTOM, and mid-month CUSTOM")
    void shouldResetBalanceAtMonthRolloverAndKeepExactConsistencyAcrossViews() {
        Category moradia = createCategory("Moradia");
        Category receitas = createCategory("Receitas");

        Recurrence rent = new Recurrence();
        ReflectionTestUtils.setField(rent, "id", UUID.randomUUID());
        rent.setDescription("Aluguel");
        rent.setAmount(new BigDecimal("2200.50"));
        rent.setType(TransactionType.EXPENSE);
        rent.setFrequency(TransactionFrequency.MONTHLY);
        rent.setStartDate(LocalDate.of(2026, 11, 5));
        rent.setDayOfMonth(5);
        rent.setTag("Recorrente");
        rent.setActive(true);
        rent.setCategory(moradia);

        stubTransactions(List.of(
                createTransaction(new BigDecimal("5000.00"), TransactionType.INCOME, LocalDate.of(2026, 9, 10), "Saldo anterior", receitas, null),
                createTransaction(new BigDecimal("10000.00"), TransactionType.INCOME, LocalDate.of(2026, 10, 5), "Salario Out", receitas, null),
                createTransaction(new BigDecimal("1250.35"), TransactionType.EXPENSE, LocalDate.of(2026, 10, 20), "Cartao Out", moradia, null),
                createTransaction(new BigDecimal("350.00"), TransactionType.EXPENSE, LocalDate.of(2026, 11, 1), "Condominio", moradia, null)
        ));
        when(recurrencesRepository.findAllByUser_IdAndActiveTrue(userId)).thenReturn(List.of(rent));

        MonthlyProjectionResponseDTO proj30 = transactionService.generateProjection(30, null, null);
        MonthlyProjectionResponseDTO proj90 = transactionService.generateProjection(90, null, null);
        MonthlyProjectionResponseDTO projNov = transactionService.generateProjection(
                30,
                LocalDate.of(2026, 11, 1),
                LocalDate.of(2026, 11, 30)
        );
        MonthlyProjectionResponseDTO projMidNov = transactionService.generateProjection(
                30,
                LocalDate.of(2026, 11, 5),
                LocalDate.of(2026, 11, 30)
        );

        // October ends at 10000 - 1250.35 = 8749.65 (September's 5000 NOT summed!)
        assertEquals(new BigDecimal("8749.65"), findDay(proj30, LocalDate.of(2026, 10, 31)).balance());

        // November resets on Nov 1: 0.00 - 350.00 = -350.00 (October's 8749.65 NOT summed!)
        LocalDate nov1 = LocalDate.of(2026, 11, 1);
        BigDecimal expectedNov1 = new BigDecimal("-350.00");
        assertEquals(expectedNov1, findDay(proj30, nov1).balance());
        assertEquals(expectedNov1, findDay(proj90, nov1).balance());
        assertEquals(expectedNov1, findDay(projNov, nov1).balance());

        // On Nov 5, active rent (-2200.50) reduces November balance to -2550.50 across ALL views (including mid-month CUSTOM!)
        LocalDate nov5 = LocalDate.of(2026, 11, 5);
        BigDecimal expectedNov5 = new BigDecimal("-2550.50");
        assertEquals(expectedNov5, findDay(proj30, nov5).balance());
        assertEquals(expectedNov5, findDay(proj90, nov5).balance());
        assertEquals(expectedNov5, findDay(projNov, nov5).balance());
        assertEquals(expectedNov5, findDay(projMidNov, nov5).balance());

        DailyBalanceResponseDTO nov5Day = findDay(projNov, nov5);
        assertEquals(1, nov5Day.transactions().size());
        TransactionResponseDTO rentDto = nov5Day.transactions().get(0);
        assertEquals(rent.getId(), rentDto.recurrenceId());
        assertEquals("Recorrente", rentDto.tag());
        assertEquals("Moradia", rentDto.category().name());

        // Check November custom summary fields
        ProjectionSummaryDTO novSummary = projNov.summary();
        assertTrue(novSummary.isCustomPeriod());
        assertEquals(LocalDate.of(2026, 11, 1), novSummary.periodStartDate());
        assertEquals(LocalDate.of(2026, 11, 30), novSummary.periodEndDate());
        // todayBalance reflects ONLY current month October up to Oct 15 (10000.00)
        assertEquals(new BigDecimal("10000.00"), novSummary.todayBalance());
        assertEquals(new BigDecimal("0.00"), novSummary.periodInflow());
        assertEquals(new BigDecimal("2550.50"), novSummary.periodOutflow());
        assertEquals(new BigDecimal("-2550.50"), novSummary.minBalance());
        assertEquals(LocalDate.of(2026, 11, 5), novSummary.minBalanceDate());
        assertEquals(1, novSummary.categories().size());
        assertEquals("Moradia", novSummary.categories().get(0).name());
        assertEquals(new BigDecimal("100.00"), novSummary.categories().get(0).pct());
        assertEquals(2, novSummary.upcoming().size());
    }

    @Test
    @DisplayName("safeDailyAllowance and current-month health metrics stay anchored on today even when viewing 90D, 12M, or a future custom month")
    void shouldPreserveTodaySafeDailyAllowanceAcrossCustomAndLongPeriods() {
        user.setSavingsTargetPercentage(new BigDecimal("40.00"));

        stubTransactions(List.of(
                createTransaction(new BigDecimal("10000.00"), TransactionType.INCOME, LocalDate.of(2026, 10, 1)),
                createTransaction(new BigDecimal("1000.00"), TransactionType.EXPENSE, LocalDate.of(2026, 10, 10)),
                createTransaction(new BigDecimal("100.00"), TransactionType.EXPENSE, FIXED_TODAY),
                createTransaction(new BigDecimal("50000.00"), TransactionType.INCOME, LocalDate.of(2026, 12, 1)),
                createTransaction(new BigDecimal("45000.00"), TransactionType.EXPENSE, LocalDate.of(2026, 12, 10))
        ));

        ProjectionSummaryDTO summary30 = transactionService.generateProjection(30, null, null).summary();
        ProjectionSummaryDTO summary90 = transactionService.generateProjection(90, null, null).summary();
        ProjectionSummaryDTO summaryDec = transactionService.generateProjection(
                30,
                LocalDate.of(2026, 12, 1),
                LocalDate.of(2026, 12, 31)
        ).summary();

        assertEquals(summary30.safeDailyAllowance(), summary90.safeDailyAllowance());
        assertEquals(summary30.safeDailyAllowance(), summaryDec.safeDailyAllowance());
        assertEquals(summary30.remainingToday(), summaryDec.remainingToday());
        assertEquals(summary30.spentToday(), summaryDec.spentToday());
        assertEquals(summary30.healthStatus(), summaryDec.healthStatus());
        assertEquals(summary30.todayBalance(), summaryDec.todayBalance());

        assertEquals(new BigDecimal("50000.00"), summaryDec.periodInflow());
        assertEquals(new BigDecimal("45000.00"), summaryDec.periodOutflow());
    }

    @Test
    @DisplayName("Paused recurrence future occurrences must not appear in projection while past occurrences are kept")
    void shouldExcludePausedRecurrenceFutureOccurrencesFromProjection() {
        Recurrence pausedRec = new Recurrence();
        ReflectionTestUtils.setField(pausedRec, "id", UUID.randomUUID());
        pausedRec.setDescription("Academia");
        pausedRec.setAmount(new BigDecimal("150.00"));
        pausedRec.setType(TransactionType.EXPENSE);
        pausedRec.setFrequency(TransactionFrequency.MONTHLY);
        pausedRec.setStartDate(LocalDate.of(2026, 10, 5));
        pausedRec.setDayOfMonth(5);
        pausedRec.setTag("Recorrente");
        pausedRec.setActive(false);

        Transaction pastEntry = createTransaction(
                new BigDecimal("150.00"), TransactionType.EXPENSE, LocalDate.of(2026, 10, 5), "Academia", null, pausedRec
        );
        Transaction futureStaleEntry = createTransaction(
                new BigDecimal("150.00"), TransactionType.EXPENSE, LocalDate.of(2026, 11, 5), "Academia", null, pausedRec
        );

        stubTransactions(List.of(pastEntry, futureStaleEntry));
        when(recurrencesRepository.findAllByUser_IdAndActiveTrue(userId)).thenReturn(List.of());

        MonthlyProjectionResponseDTO proj = transactionService.generateProjection(
                30,
                LocalDate.of(2026, 10, 1),
                LocalDate.of(2026, 11, 10)
        );

        // Past entry on Oct 5 is preserved (-150), Nov resets to 0.00 and future entry on Nov 5 is excluded
        assertEquals(new BigDecimal("-150.00"), findDay(proj, LocalDate.of(2026, 10, 5)).balance());
        assertEquals(new BigDecimal("0.00"), findDay(proj, LocalDate.of(2026, 11, 5)).balance());
        assertTrue(findDay(proj, LocalDate.of(2026, 11, 5)).transactions().isEmpty());
        assertTrue(proj.summary().upcoming().isEmpty());
    }

    @Test
    @DisplayName("Custom period validations reject missing pair, endDate < startDate, and range > 366 days")
    void shouldValidateCustomDateRangeStrictly() {
        assertThrows(IllegalArgumentException.class, () ->
                transactionService.generateProjection(30, LocalDate.of(2026, 11, 1), null));

        assertThrows(IllegalArgumentException.class, () ->
                transactionService.generateProjection(30, null, LocalDate.of(2026, 11, 30)));

        assertThrows(IllegalArgumentException.class, () ->
                transactionService.generateProjection(30, LocalDate.of(2026, 11, 30), LocalDate.of(2026, 11, 1)));

        assertThrows(IllegalArgumentException.class, () ->
                transactionService.generateProjection(30, LocalDate.of(2026, 1, 1), LocalDate.of(2027, 1, 3)));
    }

    @Test
    @DisplayName("Transactions with null category fall back to 'Outros' in both daily list and category breakdown")
    void shouldFallbackCategoryToOutrosWhenNull() {
        List<Transaction> persisted = new ArrayList<>();
        persisted.add(createTransaction(new BigDecimal("200.00"), TransactionType.EXPENSE, FIXED_TODAY.plusDays(1), "Sem categoria", null, null));

        stubTransactions(persisted);

        MonthlyProjectionResponseDTO proj = transactionService.generateProjection(30);

        DailyBalanceResponseDTO tomorrow = findDay(proj, FIXED_TODAY.plusDays(1));
        assertEquals(1, tomorrow.transactions().size());
        assertEquals(new CategoryResponseDTO(null, "Outros"), tomorrow.transactions().get(0).category());
        assertEquals("Outros", proj.summary().categories().get(0).name());
        assertEquals("Outros", proj.summary().upcoming().get(0).category());
    }

    private DailyBalanceResponseDTO findDay(MonthlyProjectionResponseDTO projection, LocalDate date) {
        return projection.days().stream()
                .filter(d -> d.date().equals(date))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Date not found in projection: " + date));
    }
}

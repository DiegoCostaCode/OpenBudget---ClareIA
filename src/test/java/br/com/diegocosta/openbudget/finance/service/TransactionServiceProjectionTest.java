package br.com.diegocosta.openbudget.finance.service;

import br.com.diegocosta.openbudget.auth.model.User;
import br.com.diegocosta.openbudget.auth.service.AuthService;
import br.com.diegocosta.openbudget.finance.dto.transaction.projection.MonthlyProjectionResponseDTO;
import br.com.diegocosta.openbudget.finance.dto.transaction.projection.ProjectionSummaryDTO;
import br.com.diegocosta.openbudget.finance.mapper.TransactionMapper;
import br.com.diegocosta.openbudget.finance.model.Transaction;
import br.com.diegocosta.openbudget.finance.model.enums.FinancialHealthStatus;
import br.com.diegocosta.openbudget.finance.model.enums.TransactionType;
import br.com.diegocosta.openbudget.finance.repositories.RecurrencesRepository;
import br.com.diegocosta.openbudget.finance.repositories.TransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TransactionServiceProjectionTest {

    @Mock
    private TransactionRepository transactionRepository;

    @Mock
    private RecurrencesRepository recurrencesRepository;

    @Mock
    private CategoryService categoryService;

    @Mock
    private TransactionMapper transactionMapper;

    @Mock
    private AuthService authService;

    @InjectMocks
    private TransactionService transactionService;

    private User user;
    private UUID userId;

    @BeforeEach
    void setUp() {
        userId = UUID.randomUUID();
        user = new User();
        user.setName("Diego");
        user.setEmail("diego@example.com");
        ReflectionTestUtils.setField(user, "id", userId);
        ReflectionTestUtils.setField(user, "createdAt", LocalDateTime.now().minusMonths(2));

        ReflectionTestUtils.setField(transactionService, "defaultSavingsTargetPercentage", new BigDecimal("30.00"));
        ReflectionTestUtils.setField(transactionService, "projectionWindowMonths", 12);

        when(authService.getAutheticatedUser()).thenReturn(user);
    }

    private Transaction createTransaction(BigDecimal amount, TransactionType type, LocalDate date) {
        Transaction t = new Transaction();
        t.setAmount(amount);
        t.setType(type);
        t.setTransactionDate(date);
        t.setUser(user);
        return t;
    }

    @Test
    @DisplayName("When user has no income registered (e.g. freelancer start of month) and has expenses, status is CRITICAL and daily allowance is 0")
    void shouldReturnCriticalAndZeroAllowanceWhenNoIncomeAndHasExpenses() {
        LocalDate today = LocalDate.now();
        List<Transaction> transactions = new ArrayList<>();
        transactions.add(createTransaction(new BigDecimal("2000.00"), TransactionType.EXPENSE, today.plusDays(5)));

        when(transactionRepository.findByUser_IdAndTransactionDateBetweenOrderByTransactionDateAsc(
                eq(userId), any(LocalDate.class), any(LocalDate.class)
        )).thenReturn(transactions);

        MonthlyProjectionResponseDTO projection = transactionService.generateProjection(30);

        assertNotNull(projection);
        ProjectionSummaryDTO summary = projection.summary();
        assertNotNull(summary);

        assertEquals(0, summary.totalMonthlyIncome().compareTo(BigDecimal.ZERO));
        assertEquals(FinancialHealthStatus.CRITICAL, summary.healthStatus());
        assertEquals(0, summary.safeDailyAllowance().compareTo(BigDecimal.ZERO));
        assertEquals(0, summary.remainingToday().compareTo(BigDecimal.ZERO));
    }

    @Test
    @DisplayName("When user configures 50% target and income is healthy, status is HEALTHY and safe daily allowance is correctly computed")
    void shouldReturnHealthyAndCorrectAllowanceWith50PercentTarget() {
        user.setSavingsTargetPercentage(new BigDecimal("50.00"));

        LocalDate today = LocalDate.now();
        LocalDate monthEnd = today.with(TemporalAdjusters.lastDayOfMonth());
        int daysRemaining = monthEnd.getDayOfMonth() - today.getDayOfMonth() + 1;

        List<Transaction> transactions = new ArrayList<>();
        // 10,000 income
        transactions.add(createTransaction(new BigDecimal("10000.00"), TransactionType.INCOME, today.withDayOfMonth(1)));
        // 2,000 fixed expenses
        transactions.add(createTransaction(new BigDecimal("2000.00"), TransactionType.EXPENSE, today.plusDays(2)));
        // 50 spent today
        transactions.add(createTransaction(new BigDecimal("50.00"), TransactionType.EXPENSE, today));

        when(transactionRepository.findByUser_IdAndTransactionDateBetweenOrderByTransactionDateAsc(
                eq(userId), any(LocalDate.class), any(LocalDate.class)
        )).thenReturn(transactions);

        MonthlyProjectionResponseDTO projection = transactionService.generateProjection(30);
        ProjectionSummaryDTO summary = projection.summary();

        assertNotNull(summary);
        assertEquals(new BigDecimal("50.00"), summary.targetSavingsPercentage());
        assertEquals(0, summary.totalMonthlyIncome().compareTo(new BigDecimal("10000.00")));
        assertEquals(0, summary.targetSavingsAmount().compareTo(new BigDecimal("5000.00")));

        // Total expenses = 2050, projected end balance = 10000 - 2050 = 7950
        assertEquals(0, summary.projectedEndBalance().compareTo(new BigDecimal("7950.00")));
        assertEquals(FinancialHealthStatus.HEALTHY, summary.healthStatus());

        // Discretionary pool remaining = 7950 - 5000 = 2950
        assertEquals(0, summary.discretionaryPoolRemaining().compareTo(new BigDecimal("2950.00")));

        // Pool with today = 2950 + 50 = 3000
        // safeDailyAllowance = 3000 / daysRemaining
        BigDecimal expectedDaily = new BigDecimal("3000.00").divide(BigDecimal.valueOf(daysRemaining), 2, java.math.RoundingMode.HALF_UP);
        assertEquals(expectedDaily, summary.safeDailyAllowance());
        assertEquals(0, summary.spentToday().compareTo(new BigDecimal("50.00")));
    }

    @Test
    @DisplayName("When month-end balance is positive but lower than savings target, status is WARNING")
    void shouldReturnWarningWhenBalancePositiveButUnderTarget() {
        // Default target = 30%
        LocalDate today = LocalDate.now();

        List<Transaction> transactions = new ArrayList<>();
        // 10,000 income -> target is 3,000
        transactions.add(createTransaction(new BigDecimal("10000.00"), TransactionType.INCOME, today.withDayOfMonth(1)));
        // 8,000 expenses -> projected balance is 2,000 (which is < 3,000 target)
        transactions.add(createTransaction(new BigDecimal("8000.00"), TransactionType.EXPENSE, today.plusDays(3)));

        when(transactionRepository.findByUser_IdAndTransactionDateBetweenOrderByTransactionDateAsc(
                eq(userId), any(LocalDate.class), any(LocalDate.class)
        )).thenReturn(transactions);

        MonthlyProjectionResponseDTO projection = transactionService.generateProjection(30);
        ProjectionSummaryDTO summary = projection.summary();

        assertNotNull(summary);
        assertEquals(FinancialHealthStatus.WARNING, summary.healthStatus());
        assertEquals(0, summary.projectedEndBalance().compareTo(new BigDecimal("2000.00")));
        // Discretionary pool is 2000 - 3000 = -1000 (negative)
        assertTrue(summary.discretionaryPoolRemaining().compareTo(BigDecimal.ZERO) < 0);
        assertEquals(0, summary.safeDailyAllowance().compareTo(BigDecimal.ZERO));
    }
}

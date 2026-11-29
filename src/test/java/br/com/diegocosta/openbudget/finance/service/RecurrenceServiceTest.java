package br.com.diegocosta.openbudget.finance.service;

import br.com.diegocosta.openbudget.auth.model.User;
import br.com.diegocosta.openbudget.auth.service.AuthService;
import br.com.diegocosta.openbudget.finance.dto.recurrence.RecurrencePatchRequestDTO;
import br.com.diegocosta.openbudget.finance.dto.recurrence.RecurrenceRequestDTO;
import br.com.diegocosta.openbudget.finance.dto.recurrence.RecurrenceResponseDTO;
import br.com.diegocosta.openbudget.finance.dto.transaction.TransactionRequestDTO;
import br.com.diegocosta.openbudget.finance.mapper.CategoryMapper;
import br.com.diegocosta.openbudget.finance.mapper.RecurrenceMapper;
import br.com.diegocosta.openbudget.finance.mapper.TransactionMapper;
import br.com.diegocosta.openbudget.finance.model.Category;
import br.com.diegocosta.openbudget.finance.model.Recurrence;
import br.com.diegocosta.openbudget.finance.model.Transaction;
import br.com.diegocosta.openbudget.finance.model.enums.TransactionFrequency;
import br.com.diegocosta.openbudget.finance.model.enums.TransactionType;
import br.com.diegocosta.openbudget.finance.repositories.RecurrencesRepository;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RecurrenceServiceTest {

    private static final LocalDate FIXED_TODAY = LocalDate.of(2026, 1, 15);
    private static final Clock FIXED_CLOCK = Clock.fixed(
            FIXED_TODAY.atStartOfDay().toInstant(ZoneOffset.UTC),
            ZoneOffset.UTC
    );

    @Mock
    private RecurrencesRepository recurrencesRepository;

    @Mock
    private TransactionService transactionService;

    @Mock
    private CategoryService categoryService;

    @Mock
    private AuthService authService;

    private RecurrenceMapper recurrenceMapper;
    private RecurrenceService recurrenceService;

    private User user;
    private UUID userId;
    private Category outrosCategory;

    @BeforeEach
    void setUp() {
        CategoryMapper categoryMapper = new CategoryMapper();
        TransactionMapper transactionMapper = new TransactionMapper(categoryMapper, categoryService);
        recurrenceMapper = new RecurrenceMapper(categoryService, categoryMapper, transactionMapper);
        recurrenceService = new RecurrenceService(
                recurrencesRepository,
                recurrenceMapper,
                transactionService,
                categoryService,
                authService
        );
        ReflectionTestUtils.setField(recurrenceService, "projectionWindowMonths", 4);
        ReflectionTestUtils.setField(recurrenceService, "clock", FIXED_CLOCK);

        userId = UUID.randomUUID();
        user = new User();
        user.setName("Diego");
        user.setEmail("diego@example.com");
        ReflectionTestUtils.setField(user, "id", userId);

        outrosCategory = new Category();
        outrosCategory.setName("Outros");
        outrosCategory.setUser(user);
        ReflectionTestUtils.setField(outrosCategory, "id", UUID.randomUUID());

        lenient().when(authService.getAutheticatedUser()).thenReturn(user);
        lenient().when(categoryService.findOrCreateByUser(any())).thenReturn(outrosCategory);
    }

    @Test
    @DisplayName("PATCH {active: false} pauses recurrence, removes future transactions, and keeps past history")
    void shouldPauseRecurrenceAndDeleteFutureTransactions() {
        UUID recId = UUID.randomUUID();
        Recurrence recurrence = new Recurrence();
        ReflectionTestUtils.setField(recurrence, "id", recId);
        recurrence.setDescription("Netflix");
        recurrence.setAmount(new BigDecimal("55.90"));
        recurrence.setType(TransactionType.EXPENSE);
        recurrence.setFrequency(TransactionFrequency.MONTHLY);
        recurrence.setStartDate(LocalDate.of(2026, 1, 10));
        recurrence.setLastOccurrence(LocalDate.of(2026, 1, 10));
        recurrence.setDayOfMonth(10);
        recurrence.setTag("Recorrente");
        recurrence.setActive(true);
        recurrence.setCategory(outrosCategory);
        recurrence.setUser(user);

        Transaction pastTx = new Transaction();
        pastTx.setTransactionDate(LocalDate.of(2026, 1, 10));
        pastTx.setAmount(new BigDecimal("55.90"));
        pastTx.setType(TransactionType.EXPENSE);
        pastTx.setDescription("Netflix");
        pastTx.setCategory(outrosCategory);

        Transaction futureTx = new Transaction();
        futureTx.setTransactionDate(LocalDate.of(2026, 2, 10));
        futureTx.setAmount(new BigDecimal("55.90"));
        futureTx.setType(TransactionType.EXPENSE);
        futureTx.setDescription("Netflix");
        futureTx.setCategory(outrosCategory);

        recurrence.setTransactions(new ArrayList<>(List.of(pastTx, futureTx)));

        when(recurrencesRepository.findByIdAndUser_Id(recId, userId)).thenReturn(Optional.of(recurrence));

        RecurrencePatchRequestDTO patch = new RecurrencePatchRequestDTO(
                null, null, null, null, null, null, null, null, null, false
        );

        RecurrenceResponseDTO response = recurrenceService.patchRecurrence(recId, patch);

        assertFalse(response.active());
        assertEquals(1, response.transactions().size());
        assertEquals(LocalDate.of(2026, 1, 10), response.transactions().get(0).transactionDate());
        verify(transactionService).deleteFutureTransactionsByRecurrence(recId, FIXED_TODAY);
        verify(transactionService, never()).createTransaction(any());
        verify(recurrencesRepository).save(recurrence);
        verify(recurrencesRepository).flush();
    }

    @Test
    @DisplayName("PATCH {active: true} reactivates a paused recurrence and materializes future transactions with safe dayOfMonth clamping")
    void shouldReactivatePausedRecurrenceAndClampShortMonths() {
        UUID recId = UUID.randomUUID();
        Recurrence recurrence = new Recurrence();
        ReflectionTestUtils.setField(recurrence, "id", recId);
        recurrence.setDescription("Fatura Cartão");
        recurrence.setAmount(new BigDecimal("1200.00"));
        recurrence.setType(TransactionType.EXPENSE);
        recurrence.setFrequency(TransactionFrequency.MONTHLY);
        recurrence.setStartDate(LocalDate.of(2026, 1, 31));
        recurrence.setLastOccurrence(LocalDate.of(2026, 1, 31));
        recurrence.setDayOfMonth(31);
        recurrence.setTag("Fatura");
        recurrence.setActive(false);
        recurrence.setCategory(outrosCategory);
        recurrence.setUser(user);

        when(recurrencesRepository.findByIdAndUser_Id(recId, userId)).thenReturn(Optional.of(recurrence));
        when(transactionService.existsByRecurrenceAndTransactionDate(eq(recId), any(LocalDate.class))).thenReturn(null);

        RecurrencePatchRequestDTO patch = new RecurrencePatchRequestDTO(
                null, null, null, null, null, null, null, null, null, true
        );

        RecurrenceResponseDTO response = recurrenceService.patchRecurrence(recId, patch);

        assertTrue(response.active());
        assertEquals("Fatura", response.tag());
        assertEquals(31, response.dayOfMonth());

        ArgumentCaptor<TransactionRequestDTO> captor = ArgumentCaptor.forClass(TransactionRequestDTO.class);
        verify(transactionService, atLeast(4)).createTransaction(captor.capture());

        List<LocalDate> generatedDates = captor.getAllValues().stream()
                .map(TransactionRequestDTO::transactionDate)
                .toList();

        // Jan 31 -> Feb 28 (clamped) -> Mar 31 (no drift!) -> Apr 30 (clamped)
        assertTrue(generatedDates.contains(LocalDate.of(2026, 1, 31)));
        assertTrue(generatedDates.contains(LocalDate.of(2026, 2, 28)));
        assertTrue(generatedDates.contains(LocalDate.of(2026, 3, 31)));
        assertTrue(generatedDates.contains(LocalDate.of(2026, 4, 30)));
    }

    @Test
    @DisplayName("Creating recurrence with omitted category and tag defaults to 'Outros' and 'Recorrente'")
    void shouldDefaultCategoryTagAndActiveOnCreate() {
        RecurrenceRequestDTO request = new RecurrenceRequestDTO(
                new BigDecimal("250.00"),
                "Plano Saúde",
                TransactionType.EXPENSE,
                null,
                null,
                3L,
                null,
                20,
                null,
                null
        );

        when(recurrencesRepository.save(any(Recurrence.class))).thenAnswer(inv -> {
            Recurrence r = inv.getArgument(0);
            ReflectionTestUtils.setField(r, "id", UUID.randomUUID());
            return r;
        });

        RecurrenceResponseDTO response = recurrenceService.createRecurrence(request);

        assertTrue(response.active());
        assertEquals("Recorrente", response.tag());
        assertEquals(20, response.dayOfMonth());
        assertEquals(TransactionFrequency.MONTHLY, response.frequency());
        assertEquals("Outros", response.category().name());
    }

    @Test
    @DisplayName("Invalid recurrence tag throws IllegalArgumentException (HTTP 400)")
    void shouldRejectInvalidTag() {
        assertThrows(IllegalArgumentException.class, () -> RecurrenceMapper.normalizeAndValidateTag("Invalido"));
    }

    @Test
    @DisplayName("PATCH recurrence owned by another user throws EntityNotFoundException (404)")
    void shouldEnforceMultiTenantIsolationOnPatch() {
        UUID recId = UUID.randomUUID();
        when(recurrencesRepository.findByIdAndUser_Id(recId, userId)).thenReturn(Optional.empty());

        RecurrencePatchRequestDTO patch = new RecurrencePatchRequestDTO(
                null, null, null, null, null, null, null, null, null, false
        );

        assertThrows(EntityNotFoundException.class, () -> recurrenceService.patchRecurrence(recId, patch));
    }
}

package br.com.diegocosta.openbudget.finance.service;

import br.com.diegocosta.openbudget.auth.model.User;
import br.com.diegocosta.openbudget.auth.service.AuthService;
import br.com.diegocosta.openbudget.finance.dto.transaction.TransactionPatchRequestDTO;
import br.com.diegocosta.openbudget.finance.dto.transaction.TransactionRequestDTO;
import br.com.diegocosta.openbudget.finance.dto.transaction.TransactionResponseDTO;
import br.com.diegocosta.openbudget.finance.mapper.CategoryMapper;
import br.com.diegocosta.openbudget.finance.mapper.TransactionMapper;
import br.com.diegocosta.openbudget.finance.model.Category;
import br.com.diegocosta.openbudget.finance.model.Transaction;
import br.com.diegocosta.openbudget.finance.model.enums.TransactionType;
import br.com.diegocosta.openbudget.finance.repositories.RecurrencesRepository;
import br.com.diegocosta.openbudget.finance.repositories.TransactionRepository;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TransactionServiceCrudTest {

    @Mock
    private TransactionRepository transactionRepository;

    @Mock
    private RecurrencesRepository recurrencesRepository;

    @Mock
    private CategoryService categoryService;

    @Mock
    private AuthService authService;

    private TransactionService transactionService;
    private User user;
    private UUID userId;

    @BeforeEach
    void setUp() {
        TransactionMapper mapper = new TransactionMapper(new CategoryMapper(), categoryService);
        transactionService = new TransactionService(
                transactionRepository,
                recurrencesRepository,
                categoryService,
                mapper,
                authService
        );

        userId = UUID.randomUUID();
        user = new User();
        user.setName("Diego");
        user.setEmail("diego@example.com");
        ReflectionTestUtils.setField(user, "id", userId);

        when(authService.getAutheticatedUser()).thenReturn(user);
    }

    private Category category(String name) {
        Category c = new Category();
        c.setName(name);
        c.setUser(user);
        ReflectionTestUtils.setField(c, "id", UUID.randomUUID());
        return c;
    }

    @Test
    @DisplayName("PATCH transaction updates only provided fields while respecting multi-tenant ownership")
    void shouldPatchTransactionFields() {
        UUID txId = UUID.randomUUID();
        Category alimentacao = category("Alimentação");
        Category transporte = category("Transporte");

        Transaction existing = new Transaction();
        ReflectionTestUtils.setField(existing, "id", txId);
        existing.setAmount(new BigDecimal("100.00"));
        existing.setDescription("Mercado");
        existing.setType(TransactionType.EXPENSE);
        existing.setTransactionDate(LocalDate.of(2026, 11, 2));
        existing.setCategory(alimentacao);
        existing.setUser(user);

        when(transactionRepository.findByIdAndUser_Id(txId, userId)).thenReturn(Optional.of(existing));
        when(categoryService.findOrCreateByUser("Transporte")).thenReturn(transporte);
        when(transactionRepository.save(existing)).thenReturn(existing);

        TransactionPatchRequestDTO patch = new TransactionPatchRequestDTO(
                new BigDecimal("145.50"),
                "Uber Aeroporto",
                null,
                null,
                "Transporte",
                null
        );

        TransactionResponseDTO result = transactionService.patchTransaction(txId, patch);

        assertEquals(new BigDecimal("145.50"), result.amount());
        assertEquals("Uber Aeroporto", result.description());
        assertEquals(TransactionType.EXPENSE, result.type());
        assertEquals(LocalDate.of(2026, 11, 2), result.transactionDate());
        assertEquals("Transporte", result.category().name());
    }

    @Test
    @DisplayName("PUT transaction with null category defaults to 'Outros'")
    void shouldDefaultCategoryToOutrosOnPut() {
        UUID txId = UUID.randomUUID();
        Category outros = category("Outros");

        Transaction existing = new Transaction();
        ReflectionTestUtils.setField(existing, "id", txId);
        existing.setUser(user);

        when(transactionRepository.findByIdAndUser_Id(txId, userId)).thenReturn(Optional.of(existing));
        when(categoryService.findOrCreateByUser(null)).thenReturn(outros);
        when(transactionRepository.save(existing)).thenReturn(existing);

        TransactionRequestDTO update = new TransactionRequestDTO(
                new BigDecimal("80.00"),
                "Despesa avulsa",
                TransactionType.EXPENSE,
                LocalDate.of(2026, 11, 10),
                null,
                null
        );

        TransactionResponseDTO result = transactionService.updateTransaction(txId, update);

        assertEquals("Outros", result.category().name());
        verify(categoryService).findOrCreateByUser(null);
    }

    @Test
    @DisplayName("PATCH transaction belonging to another user throws EntityNotFoundException (404)")
    void shouldRejectPatchForOtherUserTransaction() {
        UUID txId = UUID.randomUUID();
        when(transactionRepository.findByIdAndUser_Id(txId, userId)).thenReturn(Optional.empty());

        TransactionPatchRequestDTO patch = new TransactionPatchRequestDTO(
                new BigDecimal("50.00"), null, null, null, null, null
        );

        assertThrows(EntityNotFoundException.class, () -> transactionService.patchTransaction(txId, patch));
    }
}

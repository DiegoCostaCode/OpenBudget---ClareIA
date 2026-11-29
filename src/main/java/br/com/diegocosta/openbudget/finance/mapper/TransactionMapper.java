package br.com.diegocosta.openbudget.finance.mapper;

import br.com.diegocosta.openbudget.common.interfaces.IBaseMapper;
import br.com.diegocosta.openbudget.finance.dto.category.CategoryResponseDTO;
import br.com.diegocosta.openbudget.finance.dto.transaction.TransactionRequestDTO;
import br.com.diegocosta.openbudget.finance.dto.transaction.TransactionResponseDTO;
import br.com.diegocosta.openbudget.finance.model.Category;
import br.com.diegocosta.openbudget.finance.model.Recurrence;
import br.com.diegocosta.openbudget.finance.model.Transaction;
import br.com.diegocosta.openbudget.finance.service.CategoryService;
import lombok.AllArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
@AllArgsConstructor
public class TransactionMapper implements IBaseMapper<Transaction, TransactionRequestDTO, TransactionResponseDTO> {

    private final CategoryMapper categoryMapper;
    private final CategoryService categoryService;

    @Override
    public Transaction toEntity(TransactionRequestDTO dto) {

        Transaction transaction = new Transaction();

        transaction.setAmount(dto.amount());
        transaction.setDescription(dto.description());
        transaction.setType(dto.type());
        transaction.setTransactionDate(dto.transactionDate());

        Category category = categoryService.findOrCreateByUser(dto.category());
        transaction.setCategory(category);

        return transaction;
    }

    @Override
    public TransactionResponseDTO toDTO(Transaction entity) {

        CategoryResponseDTO category = entity.getCategory() != null
                ? categoryMapper.toDTO(entity.getCategory())
                : new CategoryResponseDTO(null, CategoryService.DEFAULT_CATEGORY_NAME);

        Recurrence recurrence = entity.getRecurrence();
        UUID recurrenceId = recurrence != null ? recurrence.getId() : null;
        String tag = recurrence != null
                ? (recurrence.getTag() != null && !recurrence.getTag().isBlank() ? recurrence.getTag() : "Recorrente")
                : null;

        return new TransactionResponseDTO(
                entity.getId(),
                entity.getAmount(),
                entity.getDescription(),
                entity.getType(),
                entity.getTransactionDate(),
                category,
                recurrenceId,
                tag
        );
    }
}

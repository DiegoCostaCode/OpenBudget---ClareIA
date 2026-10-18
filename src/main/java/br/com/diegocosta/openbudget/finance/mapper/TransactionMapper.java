package br.com.diegocosta.openbudget.finance.mapper;

import br.com.diegocosta.openbudget.finance.dto.category.CategoryResponseDTO;
import br.com.diegocosta.openbudget.finance.dto.transaction.TransactionRequestDTO;
import br.com.diegocosta.openbudget.finance.dto.transaction.TransactionResponseDTO;
import br.com.diegocosta.openbudget.common.interfaces.IBaseMapper;
import br.com.diegocosta.openbudget.finance.model.Category;
import br.com.diegocosta.openbudget.finance.model.Transaction;
import br.com.diegocosta.openbudget.finance.service.CategoryService;
import lombok.AllArgsConstructor;
import org.springframework.stereotype.Component;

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

        if (dto.category() != null) {

            Category category = categoryService.findByUser(dto.category());

            transaction.setCategory(category);
        }

        return transaction;
    }

    @Override
    public TransactionResponseDTO toDTO(Transaction entity) {

        CategoryResponseDTO category = null;

        if (entity.getCategory() != null) {
            category = categoryMapper.toDTO(entity.getCategory());
        }

        return new TransactionResponseDTO(
                entity.getId(),
                entity.getAmount(),
                entity.getDescription(),
                entity.getType(),
                entity.getTransactionDate(),
                category
                );
    }
}

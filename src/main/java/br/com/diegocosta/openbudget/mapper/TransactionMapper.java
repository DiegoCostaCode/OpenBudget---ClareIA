package br.com.diegocosta.openbudget.mapper;

import br.com.diegocosta.openbudget.dto.category.CategoryResponseDTO;
import br.com.diegocosta.openbudget.dto.transaction.TransactionRequestDTO;
import br.com.diegocosta.openbudget.dto.transaction.TransactionResponseDTO;
import br.com.diegocosta.openbudget.interfaces.IBaseMapper;
import br.com.diegocosta.openbudget.model.Category;
import br.com.diegocosta.openbudget.model.Transaction;
import br.com.diegocosta.openbudget.service.CategoryService;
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

        if (dto.category() != null) {

            Category category = categoryService.findByNameAndUser(dto.category());

            transaction.setCategory(category);
        }

        transaction.setAmount(dto.amount());
        transaction.setDescription(dto.description());
        transaction.setType(dto.type());
        transaction.setFrequency(dto.frequency());
        transaction.setTransactionDate(dto.transactionDate());
        transaction.setTransactionEndDate(dto.transactionEndDate());
        transaction.setRecorrence(dto.recurrence());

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
                entity.getFrequency(),
                entity.getTransactionDate(),
                entity.getTransactionEndDate(),
                entity.getRecorrence(),
                category
                );
    }
}

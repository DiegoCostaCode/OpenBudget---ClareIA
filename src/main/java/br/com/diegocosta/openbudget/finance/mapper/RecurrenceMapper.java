package br.com.diegocosta.openbudget.finance.mapper;

import br.com.diegocosta.openbudget.finance.dto.category.CategoryResponseDTO;
import br.com.diegocosta.openbudget.finance.dto.recurrence.RecurrenceRequestDTO;
import br.com.diegocosta.openbudget.finance.dto.recurrence.RecurrenceResponseDTO;
import br.com.diegocosta.openbudget.finance.dto.transaction.TransactionResponseDTO;
import br.com.diegocosta.openbudget.common.interfaces.IBaseMapper;
import br.com.diegocosta.openbudget.finance.model.Category;
import br.com.diegocosta.openbudget.finance.model.Recurrence;
import br.com.diegocosta.openbudget.finance.service.CategoryService;
import lombok.AllArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@AllArgsConstructor
public class RecurrenceMapper implements IBaseMapper<Recurrence, RecurrenceRequestDTO, RecurrenceResponseDTO> {

    private final CategoryService categoryService;
    private final CategoryMapper categoryMapper;
    private final TransactionMapper transactionMapper;

    @Override
    public Recurrence toEntity(RecurrenceRequestDTO dto) {

        Recurrence recurrence = new Recurrence();

        recurrence.setDescription(dto.description());
        recurrence.setAmount(dto.amount());
        recurrence.setType(dto.type());
        recurrence.setFrequency(dto.frequency());
        recurrence.setStartDate(dto.startDate());
        recurrence.setLastOccurrence(dto.startDate());
        recurrence.setOccurrences(dto.occurrences());

        if (dto.category() != null) {

            Category category = categoryService.findByUser(dto.category());

            recurrence.setCategory(category);
        }

        return recurrence;
    }

    @Override
    public RecurrenceResponseDTO toDTO(Recurrence entity) {

        CategoryResponseDTO category = null;

        if (entity.getCategory() != null) {
            category = categoryMapper.toDTO(entity.getCategory());
        }

        List<TransactionResponseDTO> transactionsDto = entity
                .getTransactions()
                .stream()
                .map(t -> transactionMapper.toDTO(t))
                .toList();

        return new RecurrenceResponseDTO(
                entity.getId(),
                entity.getAmount(),
                entity.getDescription(),
                entity.getType(),
                entity.getFrequency(),
                entity.getStartDate(),
                entity.getEndDate(),
                entity.getOccurrences(),
                category,
                transactionsDto
        );
    }
}

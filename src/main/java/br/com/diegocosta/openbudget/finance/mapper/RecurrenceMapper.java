package br.com.diegocosta.openbudget.finance.mapper;

import br.com.diegocosta.openbudget.common.interfaces.IBaseMapper;
import br.com.diegocosta.openbudget.finance.dto.category.CategoryResponseDTO;
import br.com.diegocosta.openbudget.finance.dto.recurrence.RecurrenceRequestDTO;
import br.com.diegocosta.openbudget.finance.dto.recurrence.RecurrenceResponseDTO;
import br.com.diegocosta.openbudget.finance.dto.transaction.TransactionResponseDTO;
import br.com.diegocosta.openbudget.finance.model.Category;
import br.com.diegocosta.openbudget.finance.model.Recurrence;
import br.com.diegocosta.openbudget.finance.model.enums.TransactionFrequency;
import br.com.diegocosta.openbudget.finance.service.CategoryService;
import lombok.AllArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Set;

@Component
@AllArgsConstructor
public class RecurrenceMapper implements IBaseMapper<Recurrence, RecurrenceRequestDTO, RecurrenceResponseDTO> {

    public static final String DEFAULT_TAG = "Recorrente";
    private static final Set<String> ALLOWED_TAGS = Set.of("Recorrente", "Fatura");

    private final CategoryService categoryService;
    private final CategoryMapper categoryMapper;
    private final TransactionMapper transactionMapper;

    public static String normalizeAndValidateTag(String rawTag) {
        if (rawTag == null || rawTag.isBlank()) {
            return DEFAULT_TAG;
        }
        String trimmed = rawTag.trim();
        if (!ALLOWED_TAGS.contains(trimmed)) {
            throw new IllegalArgumentException("Recurrence tag must be 'Recorrente' or 'Fatura'");
        }
        return trimmed;
    }

    public static LocalDate resolveStartDate(LocalDate startDate, Integer dayOfMonth, LocalDate today) {
        if (startDate != null) {
            return startDate;
        }
        if (dayOfMonth != null) {
            YearMonth currentMonth = YearMonth.from(today);
            LocalDate candidate = currentMonth.atDay(Math.min(dayOfMonth, currentMonth.lengthOfMonth()));
            if (candidate.isBefore(today)) {
                YearMonth nextMonth = currentMonth.plusMonths(1);
                return nextMonth.atDay(Math.min(dayOfMonth, nextMonth.lengthOfMonth()));
            }
            return candidate;
        }
        return today;
    }

    @Override
    public Recurrence toEntity(RecurrenceRequestDTO dto) {

        Recurrence recurrence = new Recurrence();

        LocalDate resolvedStartDate = resolveStartDate(dto.startDate(), dto.dayOfMonth(), LocalDate.now());
        int resolvedDayOfMonth = dto.dayOfMonth() != null ? dto.dayOfMonth() : resolvedStartDate.getDayOfMonth();
        TransactionFrequency resolvedFrequency = dto.frequency() != null ? dto.frequency() : TransactionFrequency.MONTHLY;

        recurrence.setDescription(dto.description());
        recurrence.setAmount(dto.amount());
        recurrence.setType(dto.type());
        recurrence.setFrequency(resolvedFrequency);
        recurrence.setStartDate(resolvedStartDate);
        recurrence.setLastOccurrence(resolvedStartDate);
        recurrence.setOccurrences(dto.occurrences());
        recurrence.setDayOfMonth(resolvedDayOfMonth);
        recurrence.setTag(normalizeAndValidateTag(dto.tag()));
        recurrence.setActive(dto.active() == null || dto.active());

        Category category = categoryService.findOrCreateByUser(dto.category());
        recurrence.setCategory(category);

        return recurrence;
    }

    @Override
    public RecurrenceResponseDTO toDTO(Recurrence entity) {

        CategoryResponseDTO category = entity.getCategory() != null
                ? categoryMapper.toDTO(entity.getCategory())
                : new CategoryResponseDTO(null, CategoryService.DEFAULT_CATEGORY_NAME);

        List<TransactionResponseDTO> transactionsDto = entity
                .getTransactions()
                .stream()
                .map(transactionMapper::toDTO)
                .toList();

        String tag = entity.getTag() != null && !entity.getTag().isBlank() ? entity.getTag() : DEFAULT_TAG;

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
                transactionsDto,
                entity.getEffectiveDayOfMonth(),
                tag,
                entity.isActive()
        );
    }
}

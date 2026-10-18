package br.com.diegocosta.openbudget.finance.mapper;

import br.com.diegocosta.openbudget.finance.dto.category.CategoryRequestDTO;
import br.com.diegocosta.openbudget.finance.dto.category.CategoryResponseDTO;
import br.com.diegocosta.openbudget.common.interfaces.IBaseMapper;
import br.com.diegocosta.openbudget.finance.model.Category;
import org.springframework.stereotype.Component;

@Component
public class CategoryMapper implements IBaseMapper<Category, CategoryRequestDTO, CategoryResponseDTO> {

    @Override
    public Category toEntity(CategoryRequestDTO dto) {
        Category category = new Category();

        category.setName(dto.name());

        return category;
    }

    @Override
    public CategoryResponseDTO toDTO(Category entity) {
        return new CategoryResponseDTO(
                entity.getId(),
                entity.getName()
        );
    }
}

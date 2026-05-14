package br.com.diegocosta.openbudget.mapper;

import br.com.diegocosta.openbudget.dto.category.CategoryRequestDTO;
import br.com.diegocosta.openbudget.dto.category.CategoryResponseDTO;
import br.com.diegocosta.openbudget.interfaces.IBaseMapper;
import br.com.diegocosta.openbudget.model.Category;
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

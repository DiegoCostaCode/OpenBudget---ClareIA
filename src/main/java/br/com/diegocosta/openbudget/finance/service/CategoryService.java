package br.com.diegocosta.openbudget.finance.service;


import br.com.diegocosta.openbudget.auth.service.AuthService;
import br.com.diegocosta.openbudget.finance.dto.category.CategoryRequestDTO;
import br.com.diegocosta.openbudget.finance.dto.category.CategoryResponseDTO;
import br.com.diegocosta.openbudget.finance.mapper.CategoryMapper;
import br.com.diegocosta.openbudget.finance.model.Category;
import br.com.diegocosta.openbudget.auth.model.User;
import br.com.diegocosta.openbudget.finance.repositories.CategoryRepository;
import lombok.AllArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@AllArgsConstructor
public class CategoryService {

    public static final String DEFAULT_CATEGORY_NAME = "Outros";

    private final CategoryRepository categoryRepository;
    private final CategoryMapper categoryMapper;
    private final AuthService authService;

    public Category findByUser(String name) {

        User user = authService.getAutheticatedUser();
        
        return categoryRepository
                .findByNameAndUser_Id(name, user.getId())
                .orElseThrow(() ->
                        new RuntimeException("Category not found")
                );
    }

    public Category findOrCreateByUser(String name) {
        User user = authService.getAutheticatedUser();
        String normalizedName = (name == null || name.isBlank()) ? DEFAULT_CATEGORY_NAME : name.trim();

        return categoryRepository
                .findByNameAndUser_Id(normalizedName, user.getId())
                .orElseGet(() -> {
                    Category category = new Category();
                    category.setName(normalizedName);
                    category.setUser(user);
                    return categoryRepository.save(category);
                });
    }

    public List<CategoryResponseDTO> findUsersCategories(){

        User user = authService.getAutheticatedUser();

        return categoryRepository.findByUser_Id(user.getId())
                .stream()
                .map(category -> categoryMapper.toDTO(category))
                .toList();
    }

    public CategoryResponseDTO createCategory(CategoryRequestDTO categoryRequestDTO){

        User user = authService.getAutheticatedUser();

        Category category = categoryMapper.toEntity(categoryRequestDTO);

        category.setUser(user);

        categoryRepository.save(category);

        return categoryMapper.toDTO(category);
    }


}

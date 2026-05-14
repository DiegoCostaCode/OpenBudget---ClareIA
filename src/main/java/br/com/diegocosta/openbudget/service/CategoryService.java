package br.com.diegocosta.openbudget.service;

import br.com.diegocosta.openbudget.dto.category.CategoryRequestDTO;
import br.com.diegocosta.openbudget.dto.category.CategoryResponseDTO;
import br.com.diegocosta.openbudget.mapper.CategoryMapper;
import br.com.diegocosta.openbudget.model.Category;
import br.com.diegocosta.openbudget.model.User;
import br.com.diegocosta.openbudget.repositories.CategoryRepository;
import lombok.AllArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
@AllArgsConstructor
public class CategoryService {

    private final CategoryRepository categoryRepository;
    private final CategoryMapper categoryMapper;
    private final AuthService authService;


    public List<CategoryResponseDTO> findUsersCategories(){

        User user = authService.getAutheticatedUser();

        return categoryRepository.findByUser_Id(user.getId())
                .stream()
                .map(category -> categoryMapper.toDTO(category))
                .toList();
    }

    public CategoryResponseDTO saveCategory(CategoryRequestDTO categoryRequestDTO){

        User user = authService.getAutheticatedUser();

        Category category = categoryMapper.toEntity(categoryRequestDTO);

        category.setUser(user);

        categoryRepository.save(category);

        return categoryMapper.toDTO(category);
    }


}

package br.com.diegocosta.openbudget.controller;

import br.com.diegocosta.openbudget.dto.category.CategoryRequestDTO;
import br.com.diegocosta.openbudget.dto.category.CategoryResponseDTO;
import br.com.diegocosta.openbudget.service.CategoryService;
import jakarta.validation.Valid;
import lombok.AllArgsConstructor;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/category/")
@AllArgsConstructor
public class CategoryController {

    private final CategoryService categoryService;

    @PostMapping("/")
    public ResponseEntity<CategoryResponseDTO> saveCategory(@Valid @RequestBody CategoryRequestDTO categoryRequestDTO){
        return new ResponseEntity<>(
                categoryService.saveCategory(categoryRequestDTO),
                HttpStatus.CREATED
        );
    }

    @GetMapping("/")
    public ResponseEntity<List<CategoryResponseDTO>> findUsersCategories(){
        return ResponseEntity.ok(
                categoryService.findUsersCategories()
        );
    }
}

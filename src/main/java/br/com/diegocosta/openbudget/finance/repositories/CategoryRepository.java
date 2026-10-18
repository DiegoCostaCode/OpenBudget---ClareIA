package br.com.diegocosta.openbudget.finance.repositories;

import br.com.diegocosta.openbudget.finance.model.Category;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CategoryRepository extends JpaRepository<Category, UUID> {

    Optional<Category> findById(UUID id);

    List<Category> findByUser_Id(UUID userId);

    Optional<Category> findByNameAndUser_Id(String name, UUID userId);

}

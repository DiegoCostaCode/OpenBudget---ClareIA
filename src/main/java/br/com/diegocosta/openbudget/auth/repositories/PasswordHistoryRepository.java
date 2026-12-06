package br.com.diegocosta.openbudget.auth.repositories;

import br.com.diegocosta.openbudget.auth.model.PasswordHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface PasswordHistoryRepository extends JpaRepository<PasswordHistory, UUID> {

    List<PasswordHistory> findAllByUser_IdOrderByCreatedAtDesc(UUID userId);
}

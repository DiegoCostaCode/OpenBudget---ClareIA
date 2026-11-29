package br.com.diegocosta.openbudget.finance.repositories;

import br.com.diegocosta.openbudget.finance.model.Recurrence;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface RecurrencesRepository extends JpaRepository<Recurrence, UUID> {

    Optional<Recurrence> findByIdAndUser_Id(UUID recurrenceId, UUID userId);

    List<Recurrence> findAllByUser_Id(UUID userId);

    List<Recurrence> findAllByUser_IdAndActiveTrue(UUID userId);
}

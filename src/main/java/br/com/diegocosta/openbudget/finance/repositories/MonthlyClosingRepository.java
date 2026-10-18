package br.com.diegocosta.openbudget.finance.repositories;

import br.com.diegocosta.openbudget.finance.model.MonthlyClosing;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface MonthlyClosingRepository extends JpaRepository<MonthlyClosing, UUID> {

    List<MonthlyClosing> findByUser_IdOrderByYearAscMonthAsc(UUID userId);

    Optional<MonthlyClosing> findByUser_IdAndYearAndMonth(UUID userId, Integer year, Integer month);

    Optional<MonthlyClosing> findFirstByUser_IdOrderByYearDescMonthDesc(UUID userId);
}

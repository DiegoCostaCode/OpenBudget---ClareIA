package br.com.diegocosta.openbudget.finance.service;


import br.com.diegocosta.openbudget.auth.service.AuthService;
import br.com.diegocosta.openbudget.finance.dto.savings.MonthlyClosingResponseDTO;
import br.com.diegocosta.openbudget.finance.dto.savings.SavingsSummaryResponseDTO;
import br.com.diegocosta.openbudget.finance.mapper.MonthlyClosingMapper;
import br.com.diegocosta.openbudget.finance.model.MonthlyClosing;
import br.com.diegocosta.openbudget.finance.model.Transaction;
import br.com.diegocosta.openbudget.auth.model.User;
import br.com.diegocosta.openbudget.finance.model.enums.TransactionType;
import br.com.diegocosta.openbudget.finance.repositories.MonthlyClosingRepository;
import br.com.diegocosta.openbudget.finance.repositories.TransactionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class SavingsService {

    private final MonthlyClosingRepository monthlyClosingRepository;
    private final TransactionRepository transactionRepository;
    private final MonthlyClosingMapper monthlyClosingMapper;
    private final AuthService authService;

    @Transactional
    public List<MonthlyClosingResponseDTO> getSavingsHistory() {
        User user = authService.getAutheticatedUser();
        synchronizeMonthlyClosings(user);

        return monthlyClosingRepository.findByUser_IdOrderByYearAscMonthAsc(user.getId())
                .stream()
                .map(monthlyClosingMapper::toDTO)
                .toList();
    }

    @Transactional
    public SavingsSummaryResponseDTO getSavingsSummary() {
        User user = authService.getAutheticatedUser();
        synchronizeMonthlyClosings(user);

        List<MonthlyClosing> closings = monthlyClosingRepository.findByUser_IdOrderByYearAscMonthAsc(user.getId());

        if (closings.isEmpty()) {
            return new SavingsSummaryResponseDTO(
                    BigDecimal.ZERO,
                    BigDecimal.ZERO,
                    null,
                    null,
                    0
            );
        }

        MonthlyClosing lastClosing = closings.get(closings.size() - 1);

        return new SavingsSummaryResponseDTO(
                lastClosing.getAccumulatedSavings(),
                lastClosing.getMonthlyNetSavings(),
                lastClosing.getYear(),
                lastClosing.getMonth(),
                closings.size()
        );
    }

    private void synchronizeMonthlyClosings(User user) {
        YearMonth currentYearMonth = YearMonth.now();
        YearMonth startYearMonth = YearMonth.from(user.getCreatedAt().toLocalDate());

        // Se o usuário foi criado no mês atual, ainda não há meses finalizados para fechar
        if (!startYearMonth.isBefore(currentYearMonth)) {
            return;
        }

        BigDecimal runningAccumulated = BigDecimal.ZERO;

        for (YearMonth target = startYearMonth; target.isBefore(currentYearMonth); target = target.plusMonths(1)) {
            final int year = target.getYear();
            final int month = target.getMonthValue();

            Optional<MonthlyClosing> existingOpt = monthlyClosingRepository.findByUser_IdAndYearAndMonth(user.getId(), year, month);

            if (existingOpt.isPresent()) {
                runningAccumulated = existingOpt.get().getAccumulatedSavings();
            } else {
                LocalDate startOfMonth = target.atDay(1);
                LocalDate endOfMonth = target.atEndOfMonth();

                List<Transaction> transactions = transactionRepository
                        .findByUser_IdAndTransactionDateBetweenOrderByTransactionDateAsc(user.getId(), startOfMonth, endOfMonth);

                BigDecimal totalIncome = BigDecimal.ZERO;
                BigDecimal totalExpense = BigDecimal.ZERO;

                for (Transaction t : transactions) {
                    if (t.getType() == TransactionType.INCOME) {
                        totalIncome = totalIncome.add(t.getAmount());
                    } else if (t.getType() == TransactionType.EXPENSE) {
                        totalExpense = totalExpense.add(t.getAmount());
                    }
                }

                BigDecimal monthlyNet = totalIncome.subtract(totalExpense);
                runningAccumulated = runningAccumulated.add(monthlyNet);

                MonthlyClosing closing = new MonthlyClosing();
                closing.setUser(user);
                closing.setYear(year);
                closing.setMonth(month);
                closing.setTotalIncome(totalIncome);
                closing.setTotalExpense(totalExpense);
                closing.setMonthlyNetSavings(monthlyNet);
                closing.setAccumulatedSavings(runningAccumulated);

                monthlyClosingRepository.save(closing);
            }
        }

        monthlyClosingRepository.flush();
    }
}

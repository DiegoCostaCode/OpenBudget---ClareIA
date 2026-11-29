package br.com.diegocosta.openbudget.finance.model;


import br.com.diegocosta.openbudget.auth.model.User;
import br.com.diegocosta.openbudget.common.model.base.BaseEntity;
import br.com.diegocosta.openbudget.finance.model.enums.TransactionFrequency;
import br.com.diegocosta.openbudget.finance.model.enums.TransactionType;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "recurrences", schema = "finance")
@Getter
@Setter
public class Recurrence extends BaseEntity {

    @Column(name = "amount", nullable = false)
    private BigDecimal amount;

    @Column(name = "description", nullable = false)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false)
    private TransactionType type;

    @Enumerated(EnumType.STRING)
    @Column(name = "frequency")
    private TransactionFrequency frequency;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "last_occurence", nullable = false)
    private LocalDate lastOccurrence;

    @Column(name = "ocurrences")
    private Long occurrences;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id")
    private Category category;

    @Column(name = "next_occurrence")
    private LocalDate nextExecutionDate;

    @Column(name = "active", nullable = false)
    private boolean active = true;

    @Column(name = "tag", nullable = false, length = 50)
    private String tag = "Recorrente";

    @Column(name = "day_of_month", nullable = false)
    private Integer dayOfMonth;

    @OneToMany(
            mappedBy = "recurrence",
            fetch = FetchType.LAZY,
            cascade = CascadeType.ALL,
            orphanRemoval = true
    )
    private List<Transaction> transactions = new ArrayList<>();

    @Transient
    public int getEffectiveDayOfMonth() {
        if (dayOfMonth != null && dayOfMonth >= 1 && dayOfMonth <= 31) {
            return dayOfMonth;
        }
        return startDate != null ? startDate.getDayOfMonth() : 1;
    }

    @Transient
    public LocalDate computeOccurrenceDate(long step) {
        TransactionFrequency effectiveFrequency = frequency != null ? frequency : TransactionFrequency.MONTHLY;
        return switch (effectiveFrequency) {
            case DAILY -> startDate.plusDays(step);
            case WEEKLY -> startDate.plusWeeks(step);
            case MONTHLY -> {
                int targetDay = getEffectiveDayOfMonth();
                YearMonth ym = YearMonth.from(startDate).plusMonths(step);
                yield ym.atDay(Math.min(targetDay, ym.lengthOfMonth()));
            }
            case YEARLY -> {
                int targetDay = getEffectiveDayOfMonth();
                YearMonth ym = YearMonth.from(startDate).plusYears(step);
                yield ym.atDay(Math.min(targetDay, ym.lengthOfMonth()));
            }
        };
    }

    @Transient
    public LocalDate getEndDate() {

        if (occurrences == null) {
            return null;
        }

        return computeOccurrenceDate(occurrences - 1);
    }

    public void advanceNextExecutionDate() {
        TransactionFrequency effectiveFrequency = frequency != null ? frequency : TransactionFrequency.MONTHLY;
        LocalDate baseDate = lastOccurrence != null ? lastOccurrence : startDate;

        this.nextExecutionDate =
                switch (effectiveFrequency) {

                    case DAILY ->
                            baseDate.plusDays(1);

                    case WEEKLY ->
                            baseDate.plusWeeks(1);

                    case MONTHLY -> {
                        int targetDay = getEffectiveDayOfMonth();
                        YearMonth nextMonth = YearMonth.from(baseDate).plusMonths(1);
                        yield nextMonth.atDay(Math.min(targetDay, nextMonth.lengthOfMonth()));
                    }

                    case YEARLY -> {
                        int targetDay = getEffectiveDayOfMonth();
                        YearMonth nextYear = YearMonth.from(baseDate).plusYears(1);
                        yield nextYear.atDay(Math.min(targetDay, nextYear.lengthOfMonth()));
                    }
                };
    }
}

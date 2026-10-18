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

    @Column(name="next_occurrence")
    private LocalDate nextExecutionDate;

    @OneToMany(
            mappedBy = "recurrence",
            fetch = FetchType.LAZY,
            cascade = CascadeType.ALL,
            orphanRemoval = true
    )
    private List<Transaction> transactions = new ArrayList<>();

    @Transient
    public LocalDate getEndDate() {

        if (occurrences == null) {
            return null;
        }

        long normalizedOccurrences =
                occurrences - 1;

        return switch (frequency) {

            case DAILY -> startDate.plusDays(normalizedOccurrences
            );

            case WEEKLY -> startDate.plusWeeks(
                    normalizedOccurrences
            );

            case MONTHLY -> startDate.plusMonths(
                    normalizedOccurrences
            );

            case YEARLY -> startDate.plusYears(
                    normalizedOccurrences
            );
        };
    }

    public void advanceNextExecutionDate() {

        this.nextExecutionDate =
                switch (frequency) {

                    case DAILY ->
                            lastOccurrence.plusDays(1);

                    case WEEKLY ->
                            lastOccurrence.plusWeeks(1);

                    case MONTHLY ->
                            lastOccurrence.plusMonths(1);

                    case YEARLY ->
                            lastOccurrence.plusYears(1);
                };
        
    }
}

package br.com.diegocosta.openbudget.model;

import br.com.diegocosta.openbudget.model.base.BaseEntity;
import br.com.diegocosta.openbudget.model.enums.TransactionFrequency;
import br.com.diegocosta.openbudget.model.enums.TransactionType;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

@Table(name="transactions")
@Entity
@Getter
@Setter
public class Transaction extends BaseEntity {

    @Column(name="amount", nullable=false)
    private BigDecimal amount;

    @Column(name="description", nullable=false)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "type",nullable = false)
    private TransactionType type;

    @Column(name="transaction_date", nullable = false)
    private LocalDate transactionDate;

    @ManyToOne(fetch = FetchType.LAZY, optional=false)
    @JoinColumn(name="user_id", nullable=false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional=true)
    @JoinColumn(name="category_id", nullable=true)
    private Category category;

    @Enumerated(EnumType.STRING)
    @Column(name="frequency", nullable = true)
    private TransactionFrequency frequency;

    @Column(name="end_date", nullable = true)
    private LocalDate transactionEndDate;

    @Column(name="recorrence", nullable = true)
    private Boolean recorrence;

}

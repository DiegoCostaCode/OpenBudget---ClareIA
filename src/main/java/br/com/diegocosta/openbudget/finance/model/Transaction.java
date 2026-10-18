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

@Table(name = "transactions", schema = "finance")
@Entity
@Getter
@Setter
public class Transaction extends BaseEntity {

    @Column(name = "amount", nullable = false)
    private BigDecimal amount;

    @Column(name = "description", nullable = false)
    private String description;

    @Column(name = "type", nullable = false)
    private TransactionType type;

    @Column(name = "transaction_date", nullable = false)
    private LocalDate transactionDate;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id")
    private Category category;

    @ManyToOne(fetch = FetchType.LAZY, optional = true)
    @JoinColumn(name = "recurrence_id")
    private Recurrence recurrence;
}

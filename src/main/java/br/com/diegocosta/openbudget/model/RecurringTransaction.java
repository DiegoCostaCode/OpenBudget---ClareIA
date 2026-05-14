package br.com.diegocosta.openbudget.model;

import br.com.diegocosta.openbudget.model.base.BaseEntity;
import br.com.diegocosta.openbudget.model.enums.EnumTransactionType;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.Date;

@Table(name="recurring_transaction")
@Entity
@Getter
@Setter
public class RecurringTransaction extends BaseEntity {

    @Enumerated(EnumType.STRING)
    @Column(name="type", nullable = false)
    private EnumTransactionType type;

    @Column(name="amount", nullable = false)
    private BigDecimal amount;

    @Column(name="description", nullable=false)
    private String description;

    @Column(name="frequency", nullable = false)
    private String frequency;

    @Column(name="start_date", nullable = false)
    private Date startDate;

    @Column(name="end_date", nullable = false)
    private Date endDate;

    @ManyToOne(fetch = FetchType.LAZY, optional=false)
    @JoinColumn(name="user_id", nullable=false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name="category_id")
    private Category category;

}

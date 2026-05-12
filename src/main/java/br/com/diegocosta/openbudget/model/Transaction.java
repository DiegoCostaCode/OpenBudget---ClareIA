package br.com.diegocosta.openbudget.model;

import br.com.diegocosta.openbudget.model.base.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.Date;

@Table(name="transactions")
@Entity
@Getter
@Setter
public class Transaction extends BaseEntity {

    @Column(name="amount", nullable=false)
    private BigDecimal amount;

    @Column(name="description", nullable=false)
    private String description;

    @Column(name = "type",nullable = false)
    private String type;

    @Column(name="transaction_date", nullable = false)
    private Date transactionDate;

    @ManyToOne(fetch = FetchType.LAZY, optional=false)
    @JoinColumn(name="user_id", nullable=false)
    private Users users;

    @ManyToOne(fetch = FetchType.LAZY, optional=false)
    @JoinColumn(name="category_id", nullable=false)
    private Category category;

}

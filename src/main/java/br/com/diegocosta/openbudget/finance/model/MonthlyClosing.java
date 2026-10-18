package br.com.diegocosta.openbudget.finance.model;


import br.com.diegocosta.openbudget.auth.model.User;
import br.com.diegocosta.openbudget.common.model.base.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Table(
        name = "monthly_closings",
        schema = "finance",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_monthly_closing_user_year_month", columnNames = {"user_id", "closing_year", "closing_month"})
        }
)
@Entity
@Getter
@Setter
public class MonthlyClosing extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "closing_year", nullable = false)
    private Integer year;

    @Column(name = "closing_month", nullable = false)
    private Integer month;

    @Column(name = "total_income", nullable = false)
    private BigDecimal totalIncome;

    @Column(name = "total_expense", nullable = false)
    private BigDecimal totalExpense;

    @Column(name = "monthly_net_savings", nullable = false)
    private BigDecimal monthlyNetSavings;

    @Column(name = "accumulated_savings", nullable = false)
    private BigDecimal accumulatedSavings;
}

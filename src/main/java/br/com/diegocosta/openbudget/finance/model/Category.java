package br.com.diegocosta.openbudget.finance.model;


import br.com.diegocosta.openbudget.auth.model.User;
import br.com.diegocosta.openbudget.common.model.base.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Table(
        name = "category",
        schema = "finance",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_category_name_user", columnNames = {"name", "user_id"})
        }
)
@Entity
@Getter
@Setter
public class Category extends BaseEntity {

    @Column(name="name", nullable=false)
    private String name;

    @ManyToOne(fetch = FetchType.LAZY, optional=false)
    @JoinColumn(name="user_id", nullable=false)
    private User user;

}

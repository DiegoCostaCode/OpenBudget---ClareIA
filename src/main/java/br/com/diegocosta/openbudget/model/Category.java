package br.com.diegocosta.openbudget.model;

import br.com.diegocosta.openbudget.model.base.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Table(
        name = "category",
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

package br.com.diegocosta.openbudget.model;

import br.com.diegocosta.openbudget.model.base.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

@Table(name= "categories")
@Entity
@Getter
@Setter
public class Category extends BaseEntity {

    @Column(name="name", nullable=false, unique=true)
    private String name;

}

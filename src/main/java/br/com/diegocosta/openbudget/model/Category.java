package br.com.diegocosta.openbudget.model;

import br.com.diegocosta.openbudget.model.base.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Table;

@Table(name= "category")
public class Category extends BaseEntity {

    @Column(name="name", nullable=false, unique=true)
    private String name;

}

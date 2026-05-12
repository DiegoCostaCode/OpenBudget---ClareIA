package br.com.diegocosta.openbudget.model;

import br.com.diegocosta.openbudget.model.base.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;


@Table(name="users")
@Entity
@Getter
@Setter
public class Users extends BaseEntity {

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "e_mail", nullable = false, unique = true)
    private String email;

    @Column(name = "password", nullable = false)
    private String password;
}

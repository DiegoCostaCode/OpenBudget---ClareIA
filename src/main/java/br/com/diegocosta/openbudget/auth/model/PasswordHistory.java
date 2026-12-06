package br.com.diegocosta.openbudget.auth.model;

import br.com.diegocosta.openbudget.common.model.base.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Table(name = "password_history", schema = "app_auth")
@Entity
@Getter
@Setter
public class PasswordHistory extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;
}

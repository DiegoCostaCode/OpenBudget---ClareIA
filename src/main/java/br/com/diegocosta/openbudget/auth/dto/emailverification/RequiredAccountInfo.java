package br.com.diegocosta.openbudget.auth.dto.emailverification;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Mandatory account requirement that must be completed by the user")
public enum RequiredAccountInfo {
    EMAIL_VERIFICATION
}

package br.com.diegocosta.openbudget.finance.model.enums;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Assessment of projected budget health against savings target")
public enum FinancialHealthStatus {
    @Schema(description = "Projected month-end balance meets or exceeds the savings target")
    HEALTHY,

    @Schema(description = "Projected month-end balance is positive but lower than the savings target (cannibalizing savings)")
    WARNING,

    @Schema(description = "Projected month-end balance is negative (deficit / overdraft risk)")
    CRITICAL
}

package br.com.diegocosta.openbudget.finance.dto.transaction.projection;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

@Schema(description = "Aggregated expense breakdown by category for the analyzed period")
public record CategoryBreakdownDTO(
        @Schema(description = "Category name (defaults to 'Outros' when unassigned)", example = "Moradia")
        String name,

        @Schema(description = "Total expense amount in this category during the analyzed period", example = "2400.00")
        BigDecimal total,

        @Schema(description = "Percentage share of total period outflow", example = "42.50")
        BigDecimal pct
) {
}

package br.com.diegocosta.openbudget.common.exception;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;

@Schema(description = "Standardized error response payload")
public record ErrorResponse(
        @Schema(description = "HTTP status code", example = "400")
        int status,

        @Schema(description = "Error category or reason phrase", example = "Bad Request")
        String error,

        @Schema(description = "Human-readable explanation of the error", example = "Transaction not found")
        String message,

        @Schema(description = "Timestamp when the error occurred", example = "2026-10-25T14:30:00")
        LocalDateTime timestamp,

        @Schema(description = "Request URI path that triggered the error", example = "/transaction/")
        String path
) {
}

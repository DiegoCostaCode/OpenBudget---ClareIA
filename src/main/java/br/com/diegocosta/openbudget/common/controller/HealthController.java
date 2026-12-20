package br.com.diegocosta.openbudget.common.controller;

import br.com.diegocosta.openbudget.common.dto.health.HealthResponseDTO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.sql.DataSource;
import java.sql.Connection;
import java.time.Instant;

@Slf4j
@RestController
@RequestMapping("/health")
@RequiredArgsConstructor
@Tag(name = "Health", description = "Endpoints for checking system and database health status")
public class HealthController {

    private final DataSource dataSource;

    @Operation(
            summary = "Check application health",
            description = "Checks application liveness and validates database connectivity."
    )
    @SecurityRequirements
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Application and database are UP"),
            @ApiResponse(responseCode = "503", description = "Application or database is DOWN")
    })
    @GetMapping({"", "/"})
    public ResponseEntity<HealthResponseDTO> checkHealth() {
        boolean dbHealthy = isDatabaseHealthy();

        HealthResponseDTO response = new HealthResponseDTO(
                dbHealthy ? "UP" : "DOWN",
                dbHealthy ? "UP" : "DOWN",
                Instant.now()
        );

        CacheControl noCache = CacheControl.noStore().mustRevalidate();

        if (dbHealthy) {
            return ResponseEntity.ok()
                    .cacheControl(noCache)
                    .body(response);
        } else {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .cacheControl(noCache)
                    .body(response);
        }
    }

    private boolean isDatabaseHealthy() {
        try (Connection connection = dataSource.getConnection()) {
            return connection.isValid(2);
        } catch (Exception ex) {
            Throwable rootCause = ex;
            while (rootCause.getCause() != null && rootCause.getCause() != rootCause) {
                rootCause = rootCause.getCause();
            }
            if (rootCause != ex && rootCause.getMessage() != null) {
                log.error("Database health check failed: {} (root cause: {}: {})",
                        ex.getMessage(), rootCause.getClass().getSimpleName(), rootCause.getMessage());
            } else {
                log.error("Database health check failed: {}", ex.getMessage());
            }
            return false;
        }
    }
}

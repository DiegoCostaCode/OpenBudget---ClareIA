package br.com.diegocosta.openbudget.common.observability;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalManagementPort;
import org.springframework.boot.test.web.server.LocalServerPort;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "management.server.port=18081"
)
class ActuatorPortIsolationTest {

    @LocalServerPort
    private int serverPort;

    @LocalManagementPort
    private int managementPort;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    @Test
    @DisplayName("Actuator Prometheus and health endpoints are accessible on internal management port and blocked on app port")
    void shouldExposeActuatorOnlyOnManagementPort() throws Exception {
        HttpResponse<String> prometheusResponse = httpClient.send(
                HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + managementPort + "/actuator/prometheus"))
                        .GET()
                        .build(),
                HttpResponse.BodyHandlers.ofString()
        );

        assertEquals(200, prometheusResponse.statusCode());
        assertTrue(prometheusResponse.body().contains("hikaricp_connections"));
        assertTrue(prometheusResponse.body().contains("jvm_memory_used_bytes"));

        HttpResponse<String> healthResponse = httpClient.send(
                HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + managementPort + "/actuator/health"))
                        .GET()
                        .build(),
                HttpResponse.BodyHandlers.ofString()
        );

        assertEquals(200, healthResponse.statusCode());
        assertTrue(healthResponse.body().contains("\"status\":\"UP\""));

        HttpResponse<String> appPortResponse = httpClient.send(
                HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + serverPort + "/actuator/prometheus"))
                        .GET()
                        .build(),
                HttpResponse.BodyHandlers.ofString()
        );

        assertNotEquals(200, appPortResponse.statusCode());
    }
}

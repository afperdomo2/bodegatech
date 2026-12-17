package com.afperdomo.bodegatech.common.observability;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalManagementPort;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifica los endpoints de salud y métricas de Actuator y que viven en el puerto de
 * management, no en el de la API. Usa PostgreSQL en Testcontainers, por lo que requiere
 * Docker en ejecución.
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "app.api-key=test-api-key",
                "app.aws.access-key-id=test",
                "app.aws.secret-access-key=test",
                "management.server.port=0"
        }
)
@ActiveProfiles("test")
@Testcontainers
class ActuatorHealthIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16-alpine");

    @LocalServerPort
    private int port;

    @LocalManagementPort
    private int managementPort;

    private final HttpClient httpClient = HttpClient.newHttpClient();

    @Test
    void healthReportsUp() throws Exception {
        HttpResponse<String> response = get(managementPort, "/actuator/health");

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).contains("\"status\":\"UP\"");
    }

    @Test
    void livenessReportsUp() throws Exception {
        HttpResponse<String> response = get(managementPort, "/actuator/health/liveness");

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).contains("\"status\":\"UP\"");
    }

    @Test
    void readinessReportsUpWhenDatabaseIsAvailable() throws Exception {
        HttpResponse<String> response = get(managementPort, "/actuator/health/readiness");

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).contains("\"status\":\"UP\"");
    }

    @Test
    void mainPortDoesNotExposeActuatorHealth() throws Exception {
        HttpResponse<String> response = get(port, "/actuator/health");

        assertThat(response.statusCode()).isEqualTo(404);
    }

    @Test
    void prometheusExposesMetricsOnManagementPort() throws Exception {
        HttpResponse<String> response = get(managementPort, "/actuator/prometheus");

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body())
                .contains("jvm_memory_used_bytes")
                .contains("application=\"bodegatech\"");
    }

    @Test
    void prometheusIsNotExposedOnMainPort() throws Exception {
        HttpResponse<String> response = get(port, "/actuator/prometheus");

        assertThat(response.statusCode()).isEqualTo(404);
    }

    @Test
    void swaggerDocumentsObservabilityEndpoints() throws Exception {
        HttpResponse<String> response = get(port, "/docs");

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body())
                .contains("/actuator/health/liveness")
                .contains("/actuator/health/readiness")
                .contains("/actuator/prometheus")
                .contains("Observabilidad");
    }

    private HttpResponse<String> get(int targetPort, String path) throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + targetPort + path))
                .GET()
                .build();
        return httpClient.send(request, HttpResponse.BodyHandlers.ofString());
    }
}

package com.afperdomo.bodegatech.config;

import com.afperdomo.bodegatech.config.openapi.RoleDocumentation;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeIn;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.servers.Server;
import io.swagger.v3.oas.models.tags.Tag;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.info.BuildProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * Configuración de OpenAPI / Swagger.
 * Define la documentación de la API con información y servidores.
 *
 * <p>Los endpoints de Actuator (salud y métricas) no forman parte del escaneo de controladores
 * de SpringDoc, por lo que se declaran explícitamente con un {@link OpenApiCustomizer}:
 * así aparecen en Swagger UI sin exponer el resto de endpoints de Actuator ni activar
 * {@code springdoc.show-actuator}.
 */
@Configuration
@SecurityScheme(
        name = "sessionAuth",
        type = SecuritySchemeType.APIKEY,
        in = SecuritySchemeIn.COOKIE,
        paramName = "BODEGATECH_SESSION",
        description = "Sesión creada por POST /api/auth/login. La cookie es HttpOnly.")
@SecurityScheme(
        name = "internalApiKey",
        type = SecuritySchemeType.APIKEY,
        in = SecuritySchemeIn.HEADER,
        paramName = "X-Internal-Api-Key",
        description = "Secreto compartido para callbacks internos de Lambda.")
public class OpenApiConfig {

    private static final String OBSERVABILITY_TAG = "Observabilidad";

    @Value("${management.server.port:8081}")
    private int managementPort;

    @Bean
    public OpenAPI customOpenAPI(ObjectProvider<BuildProperties> buildPropertiesProvider) {
        BuildProperties buildProperties = buildPropertiesProvider.getIfAvailable();
        String version = buildProperties != null ? buildProperties.getVersion() : "0.0.0-SNAPSHOT";
        return new OpenAPI()
                .servers(List.of(
                        new Server()
                                .url("http://localhost:8080")
                                .description("Servidor de desarrollo"),
                        new Server()
                                .url("http://localhost:8080")
                                .description("Servidor de producción")
                ))
                .info(new Info()
                        .title("BodegaTech API")
                        .version(version)
                        .description("API de gestión de bodega y almacén. Sistema para administrar productos, "
                                + "inventario y operaciones logísticas."
                                + RoleDocumentation.legendMarkdown())
                        .contact(new Contact()
                                .name("BodegaTech Support")
                                .email("support@bodegatech.com")
                                .url("https://bodegatech.com"))
                        .license(new License()
                                .name("PolyForm Noncommercial 1.0.0")
                                .url("https://github.com/afperdomo2/bodegatech/blob/main/LICENSE.md"))
                )
                .addSecurityItem(new SecurityRequirement().addList("sessionAuth"))
                .addTagsItem(new Tag()
                        .name(OBSERVABILITY_TAG)
                        .description("Endpoints de salud para orquestadores y monitoreo"));
    }

    /**
     * Agrega al documento OpenAPI los endpoints de Actuator (salud y métricas).
     *
     * @return customizer que registra los paths de observabilidad
     */
    @Bean
    public OpenApiCustomizer observabilityOpenApiCustomizer() {
        return openApi -> {
            openApi.path("/actuator/health", healthPathItem(
                    "getHealth",
                    "Estado de salud agregado",
                    "Combina liveness y readiness. Responde 200 si todos los componentes están UP y 503 si alguno está DOWN."));
            openApi.path("/actuator/health/liveness", healthPathItem(
                    "getHealthLiveness",
                    "Liveness probe",
                    "Indica si el proceso está vivo. No depende de PostgreSQL ni de otros servicios externos."));
            openApi.path("/actuator/health/readiness", healthPathItem(
                    "getHealthReadiness",
                    "Readiness probe",
                    "Indica si la aplicación puede recibir tráfico. Incluye el estado de PostgreSQL."));
            openApi.path("/actuator/prometheus", prometheusPathItem());
        };
    }

    /**
     * PathItem del endpoint de métricas para Prometheus.
     *
     * <p>La respuesta es texto plano en formato Prometheus 0.0.4, no JSON. Igual que los
     * probes, declara el puerto de management como server.
     */
    private PathItem prometheusPathItem() {
        StringSchema schema = new StringSchema();
        schema.setExample("# HELP jvm_memory_used_bytes Used bytes of a given JVM memory area.\n"
                + "jvm_memory_used_bytes{application=\"bodegatech\",area=\"heap\"} 1.0E8");

        MediaType mediaType = new MediaType();
        mediaType.setSchema(schema);

        Content content = new Content();
        content.addMediaType("text/plain", mediaType);

        return new PathItem().get(new Operation()
                .operationId("getPrometheusMetrics")
                .tags(List.of(OBSERVABILITY_TAG))
                .summary("Métricas para Prometheus")
                .description("Métricas de Micrometer en formato de texto Prometheus 0.0.4. "
                        + "Prometheus las scrapea desde el puerto de management.")
                .servers(List.of(new Server().url("http://localhost:" + managementPort)))
                .security(List.of())
                .responses(new ApiResponses()
                        .addApiResponse("200", new ApiResponse()
                                .description("Métricas en texto plano")
                                .content(content))));
    }

    /**
     * Construye el {@link PathItem} de un probe de salud con sus respuestas 200/503.
     *
     * <p>Actuator vive en el puerto de management, así que la operación declara su propio
     * {@code server}; sin él, «Try it out» apuntaría al puerto de la API y daría 404.
     */
    private PathItem healthPathItem(String operationId, String summary, String description) {
        return new PathItem().get(new Operation()
                .operationId(operationId)
                .tags(List.of(OBSERVABILITY_TAG))
                .summary(summary)
                .description(description)
                .servers(List.of(new Server().url("http://localhost:" + managementPort)))
                .security(List.of())
                .responses(new ApiResponses()
                        .addApiResponse("200", healthResponse("Servicio saludable (UP)", "UP"))
                        .addApiResponse("503", healthResponse("Servicio no disponible (DOWN)", "DOWN"))));
    }

    /**
     * Respuesta con el cuerpo estándar de Actuator: {"status":"UP"|"DOWN"}.
     */
    private ApiResponse healthResponse(String description, String statusExample) {
        StringSchema statusSchema = new StringSchema();
        statusSchema.setEnum(List.of("UP", "DOWN"));
        statusSchema.setExample(statusExample);

        ObjectSchema bodySchema = new ObjectSchema();
        bodySchema.addProperty("status", statusSchema);
        bodySchema.setRequired(List.of("status"));

        MediaType mediaType = new MediaType();
        mediaType.setSchema(bodySchema);

        Content content = new Content();
        content.addMediaType("application/json", mediaType);

        return new ApiResponse()
                .description(description)
                .content(content);
    }
}

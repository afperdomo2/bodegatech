package com.afperdomo.bodegatech.config;

import jakarta.annotation.PostConstruct;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * Interceptor que valida el header X-Internal-Api-Key en endpoints internos.
 * Usado para proteger callbacks de servicios internos (ej: Lambda) sin JWT.
 * Registrado únicamente en rutas internas — no interfiere con endpoints públicos ni JWT futuros.
 */
@Component
public class ApiKeyInterceptor implements HandlerInterceptor {

    private static final String API_KEY_HEADER = "X-Internal-Api-Key";

    @Value("${app.api-key}")
    private String apiKey;

    /**
     * Falla al arrancar si la API key no está configurada o llega vacía.
     *
     * <p>Sin esta comprobación un {@code API_KEY=} vacío dejaría el callback interno
     * accesible con un header vacío, porque {@code "".equals("")} es verdadero.
     *
     * @throws IllegalStateException si la clave es nula o solo espacios
     */
    @PostConstruct
    void validateConfiguration() {
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException(
                    "API_KEY es obligatoria y no puede estar vacía: configura el secreto del header "
                            + API_KEY_HEADER);
        }
    }

    /**
     * Valida que el request contenga el header X-Internal-Api-Key con el valor correcto.
     * Retorna 403 si el header está ausente o no coincide.
     *
     * <p>La comparación es en tiempo constante para no filtrar la clave por el tiempo
     * de respuesta.
     *
     * @param request  HTTP request entrante
     * @param response HTTP response
     * @param handler  handler destino
     * @return true si la API Key es válida, false si no (responde 403 directamente)
     */
    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        String incomingKey = request.getHeader(API_KEY_HEADER);

        if (incomingKey == null || !keysMatch(incomingKey)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN, "API Key inválida o ausente");
            return false;
        }

        return true;
    }

    private boolean keysMatch(String incomingKey) {
        return MessageDigest.isEqual(
                incomingKey.getBytes(StandardCharsets.UTF_8),
                apiKey.getBytes(StandardCharsets.UTF_8));
    }
}

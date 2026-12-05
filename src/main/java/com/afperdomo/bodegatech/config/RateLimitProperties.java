package com.afperdomo.bodegatech.config;

import jakarta.validation.constraints.Min;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

/**
 * Configuración de los límites de peticiones de la API ({@code app.rate-limit.*}).
 *
 * <p>Los límites protegen los endpoints públicos de autenticación del abuso: máximo de
 * peticiones por minuto y por IP. {@code clientIpHeader} indica el header donde el proxy de
 * borde deja la IP real del cliente; si está vacío se usa la IP del socket.
 */
@Getter
@Setter
@Component
@Validated
@ConfigurationProperties(prefix = "app.rate-limit")
public class RateLimitProperties {

    /** Activa o desactiva el límite por IP sin desplegar. */
    private boolean enabled = true;

    /** Peticiones por minuto permitidas a {@code POST /api/auth/login} por IP. */
    @Min(1)
    private int loginPerMinute = 10;

    /** Peticiones por minuto permitidas a {@code POST /api/auth/register} por IP. */
    @Min(1)
    private int registerPerMinute = 5;

    /**
     * Header del proxy de borde con la IP del cliente (por ejemplo {@code CF-Connecting-IP}).
     * Vacío en local: se usa la IP del socket.
     */
    private String clientIpHeader = "";
}

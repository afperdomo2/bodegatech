package com.afperdomo.bodegatech.common.health;

import io.swagger.v3.oas.annotations.Hidden;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoint mínimo de salud para el balanceador (ALB).
 *
 * <p>Actuator vive en el puerto de management (8081) y no se publica; el ALB
 * necesita una ruta HTTP en el 8080. No consulta la base de datos: la readiness
 * real sigue en {@code /actuator/health/readiness}.
 */
@RestController
@Hidden
public class HealthController {

    @GetMapping(value = "/healthz", produces = MediaType.TEXT_PLAIN_VALUE)
    public String health() {
        return "ok";
    }
}

package com.afperdomo.bodegatech.common.observability;

import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoint de desarrollo para generar un 500 controlado.
 *
 * <p>Sirve para comprobar el panel «Tasa de 5xx» y la alerta {@code HighErrorRate} sin
 * provocar una caída real. Solo existe en el perfil {@code dev}: no debe llegar a producción.
 *
 * <p>Vive fuera de {@code /api} para no exigir sesión; la excepción la traduce
 * {@code GlobalExceptionHandler} a un {@code ProblemDetail} 500.
 */
@RestController
@Profile("dev")
class DemoErrorController {

    @GetMapping("/demo/error")
    void error() {
        throw new IllegalStateException("Error de prueba para observabilidad");
    }
}

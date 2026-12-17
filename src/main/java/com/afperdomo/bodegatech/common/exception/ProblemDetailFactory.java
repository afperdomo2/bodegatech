package com.afperdomo.bodegatech.common.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;

import java.net.URI;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

/**
 * Construye los {@link ProblemDetail} de la API con el formato común
 * (type, title, instance y timestamp).
 */
public final class ProblemDetailFactory {

    public static final String BASE_TYPE = "https://bodegatech.com/errors/";

    private ProblemDetailFactory() {
    }

    /**
     * Crea un {@link ProblemDetail} con el tipo, título, instancia y timestamp de la API.
     *
     * @param status   código HTTP de la respuesta
     * @param typeSlug slug que identifica el tipo de error
     * @param title    título legible del error
     * @param detail   detalle del error
     * @param instance ruta de la petición
     * @return problema listo para serializar
     */
    public static ProblemDetail create(HttpStatus status, String typeSlug, String title,
            String detail, String instance) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setType(URI.create(BASE_TYPE + typeSlug));
        problem.setTitle(title);
        problem.setInstance(URI.create(instance));
        problem.setProperty("timestamp", LocalDateTime.now().truncatedTo(ChronoUnit.MILLIS).toString());
        return problem;
    }
}

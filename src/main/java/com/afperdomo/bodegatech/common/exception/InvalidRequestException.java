package com.afperdomo.bodegatech.common.exception;

/**
 * Error de validación de la solicitud no expresable con Bean Validation,
 * como un parámetro de consulta inválido o una regla cruzada entre campos.
 *
 * <p>El {@code field} es opcional: si se indica, la respuesta lo incluye en la
 * propiedad {@code errors} de {@code ProblemDetail}.
 */
public class InvalidRequestException extends RuntimeException {

    private final String field;

    public InvalidRequestException(String field, String message) {
        super(message);
        this.field = field;
    }

    public InvalidRequestException(String message) {
        this(null, message);
    }

    public String getField() {
        return field;
    }
}

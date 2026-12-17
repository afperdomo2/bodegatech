package com.afperdomo.bodegatech.common.idempotency;

/**
 * Estado de una clave de idempotencia.
 *
 * <p>{@link #PROCESSING} mientras la petición original se está ejecutando;
 * {@link #COMPLETED} cuando ya hay una respuesta que se puede repetir;
 * {@link #FAILED} cuando el servidor falló y el cliente puede reintentar.
 */
public enum IdempotencyStatus {
    PROCESSING,
    COMPLETED,
    FAILED
}

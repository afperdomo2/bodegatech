package com.afperdomo.bodegatech.common.exception;

import java.io.IOException;

/**
 * El cuerpo de la petición supera el límite configurado en
 * {@code RequestBodyLimitFilter}.
 *
 * <p>Extiende {@link IOException} porque la lanza el flujo de entrada al leer el body; el
 * manejador global la traduce a 413, incluso cuando Jackson la envuelve en
 * {@code HttpMessageNotReadableException}.
 */
public class PayloadTooLargeException extends IOException {

    private final long maxBytes;

    public PayloadTooLargeException(long maxBytes) {
        super("El cuerpo de la petición supera el máximo permitido de "
                + (maxBytes / (1024 * 1024)) + " MB");
        this.maxBytes = maxBytes;
    }

    public long getMaxBytes() {
        return maxBytes;
    }
}

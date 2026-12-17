package com.afperdomo.bodegatech.common.exception;

import lombok.Getter;

/**
 * Se lanza cuando una cuenta supera el máximo de intentos de login fallidos y debe esperar
 * antes de volver a intentarlo. {@code GlobalExceptionHandler} la traduce a 429 con
 * {@code Retry-After}.
 */
@Getter
public class AccountLockedException extends RuntimeException {

    /** Segundos que faltan para que la cuenta admita un nuevo intento. */
    private final long retryAfterSeconds;

    public AccountLockedException(long retryAfterSeconds) {
        super("Demasiados intentos fallidos. Inténtalo de nuevo en "
                + retryAfterSeconds + " segundos.");
        this.retryAfterSeconds = retryAfterSeconds;
    }
}

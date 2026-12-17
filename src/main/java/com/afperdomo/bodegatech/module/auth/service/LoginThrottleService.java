package com.afperdomo.bodegatech.module.auth.service;

import com.afperdomo.bodegatech.common.exception.AccountLockedException;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.EstimationProbe;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Duration;

/**
 * Limita los intentos de login fallidos por cuenta.
 *
 * <p>Cada email tiene un <em>token bucket</em> con capacidad {@code app.auth.max-failed-attempts}
 * que se rellena de forma gradual a lo largo de {@code app.auth.lockout-minutes}. Solo los
 * intentos con credenciales inválidas consumen tokens; un login correcto vacía el contador. Así
 * un ataque de diccionario contra una sola cuenta se frena aunque cambie de IP, y el bloqueo es
 * temporal: no requiere intervención.
 *
 * <p>El estado vive en memoria con expiración y es por instancia. Es suficiente para el
 * despliegue actual de una sola instancia; si se escala horizontalmente hay que compartir el
 * contador (Redis u otro almacén).
 */
@Service
public class LoginThrottleService {

    private static final long MAX_BUCKETS = 10_000;

    private final int maxFailedAttempts;
    private final Duration window;
    private final Cache<String, Bucket> buckets;

    public LoginThrottleService(
            @Value("${app.auth.max-failed-attempts:5}") int maxFailedAttempts,
            @Value("${app.auth.lockout-minutes:15}") long lockoutMinutes) {

        if (maxFailedAttempts < 1 || lockoutMinutes < 1) {
            throw new IllegalStateException(
                    "app.auth.max-failed-attempts y app.auth.lockout-minutes deben ser mayores que 0");
        }
        this.maxFailedAttempts = maxFailedAttempts;
        this.window = Duration.ofMinutes(lockoutMinutes);
        this.buckets = Caffeine.newBuilder()
                .maximumSize(MAX_BUCKETS)
                .expireAfterAccess(this.window.multipliedBy(2))
                .build();
    }

    /**
     * Comprueba si la cuenta puede intentar un login sin consumir un intento.
     *
     * @param email email normalizado de la cuenta
     * @throws AccountLockedException si el contador está agotado
     */
    public void assertAllowed(String email) {
        EstimationProbe probe = bucketFor(email).estimateAbilityToConsume(1);
        if (!probe.canBeConsumed()) {
            throw new AccountLockedException(retryAfterSeconds(probe.getNanosToWaitForRefill()));
        }
    }

    /**
     * Registra un intento fallido de login. No hace nada si el contador ya está agotado.
     *
     * @param email email normalizado de la cuenta
     */
    public void recordFailure(String email) {
        bucketFor(email).tryConsume(1);
    }

    /**
     * Olvida los fallos acumulados tras un login correcto.
     *
     * @param email email normalizado de la cuenta
     */
    public void recordSuccess(String email) {
        buckets.invalidate(email);
    }

    private Bucket bucketFor(String email) {
        return buckets.get(email, key -> Bucket.builder()
                .addLimit(limit -> limit
                        .capacity(maxFailedAttempts)
                        .refillGreedy(maxFailedAttempts, window))
                .build());
    }

    private static long retryAfterSeconds(long nanos) {
        return Math.max(1, (nanos + 999_999_999) / 1_000_000_000);
    }
}

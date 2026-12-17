package com.afperdomo.bodegatech.common.idempotency;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDateTime;

/**
 * Purga diaria de las claves de idempotencia vencidas.
 *
 * <p>Sin esta limpieza la tabla crecería con cada POST de escritura. La ventana la
 * fija {@link IdempotencyFilter}: 5 minutos para ejecuciones en curso y 24 horas
 * para respuestas completadas.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class IdempotencyCleanupJob {

    private final IdempotencyKeyRepository repository;
    private final Clock clock;

    /** Borra las claves cuyo {@code expires_at} ya pasó. */
    @Scheduled(cron = "0 0 3 * * *")
    public void purgeExpired() {
        int deleted = repository.deleteExpired(LocalDateTime.now(clock));
        if (deleted > 0) {
            log.info("Claves de idempotencia expiradas eliminadas: {}", deleted);
        }
    }
}

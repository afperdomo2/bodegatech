package com.afperdomo.bodegatech.common.idempotency;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/**
 * Verifica que la purga use el reloj inyectado y borre por {@code expires_at}.
 */
class IdempotencyCleanupJobTest {

    private final IdempotencyKeyRepository repository = mock(IdempotencyKeyRepository.class);
    private final IdempotencyCleanupJob job = new IdempotencyCleanupJob(repository,
            Clock.fixed(Instant.parse("2026-12-04T10:00:00Z"), ZoneOffset.UTC));

    @Test
    void purgesKeysExpiredBeforeNow() {
        job.purgeExpired();

        verify(repository).deleteExpired(LocalDateTime.of(2026, 12, 4, 10, 0));
    }
}

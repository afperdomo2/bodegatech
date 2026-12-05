package com.afperdomo.bodegatech.common.idempotency;

import com.afperdomo.bodegatech.module.user.entity.User;
import com.afperdomo.bodegatech.module.user.enums.UserRole;
import com.afperdomo.bodegatech.module.user.repository.UserRepository;
import com.afperdomo.bodegatech.support.AbstractPostgresIntegrationSupport;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.LocalDateTime;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Verifica el esquema real de {@code idempotency_keys}: clave compuesta, JSONB y purga.
 */
class IdempotencyKeyRepositoryTest extends AbstractPostgresIntegrationSupport {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 4, 10, 0);

    @Autowired
    private IdempotencyKeyRepository repository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private EntityManager entityManager;

    private UUID userId;

    @BeforeEach
    void createUser() {
        User user = userRepository.saveAndFlush(User.builder()
                .name("Usuario idempotencia")
                .email("idem-" + UUID.randomUUID().toString().substring(0, 8) + "@example.com")
                .passwordHash("{bcrypt}hash")
                .roles(Set.of(UserRole.OPERADOR))
                .isActive(true)
                .build());
        userId = user.getId();
    }

    @Test
    void savesAndFindsByCompositeKey() {
        repository.saveAndFlush(record("abc", IdempotencyStatus.PROCESSING, null, null, NOW.plusMinutes(5)));
        entityManager.clear();

        assertThat(repository.findById(id("abc"))).isPresent()
                .get()
                .satisfies(stored -> {
                    assertThat(stored.getStatus()).isEqualTo(IdempotencyStatus.PROCESSING);
                    assertThat(stored.getRequestHash()).isEqualTo("hash-abc");
                });
    }

    @Test
    void roundTripsTheJsonBody() {
        repository.saveAndFlush(record("abc", IdempotencyStatus.COMPLETED, 201,
                "{\"success\":true,\"data\":{\"id\":\"1\"}}", NOW.plusHours(24)));
        entityManager.clear();

        String body = repository.findById(id("abc")).orElseThrow().getResponseBody();

        assertThat(body).contains("\"success\"", "\"data\"", "\"id\"");
    }

    @Test
    void rejectsTheSameKeyForTheSameUserAndPath() {
        repository.saveAndFlush(record("abc", IdempotencyStatus.PROCESSING, null, null, NOW.plusMinutes(5)));

        assertThatThrownBy(() -> repository.saveAndFlush(
                record("abc", IdempotencyStatus.PROCESSING, null, null, NOW.plusMinutes(5))))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void allowsTheSameKeyForAnotherPath() {
        repository.saveAndFlush(record("abc", IdempotencyStatus.PROCESSING, null, null, NOW.plusMinutes(5)));
        repository.saveAndFlush(IdempotencyKey.builder()
                .userId(userId).method("POST").path("/api/products").key("abc")
                .requestHash("hash-abc").status(IdempotencyStatus.PROCESSING)
                .createdAt(NOW).expiresAt(NOW.plusMinutes(5))
                .build());
        entityManager.clear();

        assertThat(repository.findById(new IdempotencyKeyId(userId, "POST", "/api/products", "abc")))
                .isPresent();
        assertThat(repository.findById(id("abc"))).isPresent();
    }

    @Test
    void deleteExpiredRemovesOnlyPastRows() {
        repository.saveAndFlush(record("vieja", IdempotencyStatus.COMPLETED, 201, "{}", NOW.minusMinutes(1)));
        repository.saveAndFlush(record("nueva", IdempotencyStatus.COMPLETED, 201, "{}", NOW.plusHours(1)));

        int deleted = repository.deleteExpired(NOW);
        entityManager.clear();

        assertThat(deleted).isEqualTo(1);
        assertThat(repository.findById(id("vieja"))).isEmpty();
        assertThat(repository.findById(id("nueva"))).isPresent();
    }

    private IdempotencyKeyId id(String key) {
        return new IdempotencyKeyId(userId, "POST", "/api/movements", key);
    }

    private IdempotencyKey record(String key, IdempotencyStatus status, Integer code, String body,
            LocalDateTime expiresAt) {
        return IdempotencyKey.builder()
                .userId(userId).method("POST").path("/api/movements").key(key)
                .requestHash("hash-" + key)
                .status(status)
                .responseCode(code)
                .responseBody(body)
                .createdAt(NOW)
                .expiresAt(expiresAt)
                .build();
    }
}

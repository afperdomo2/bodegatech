package com.afperdomo.bodegatech.common.idempotency;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.springframework.data.domain.Persistable;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Registro de una clave de idempotencia enviada por un cliente en un POST de escritura.
 *
 * <p>Guarda la huella de la petición y la respuesta original para repetirla en un
 * reintento sin volver a ejecutar el efecto. La clave primaria es
 * {@code (user_id, method, path, idempotency_key)}: la misma clave en dos endpoints
 * distintos no colisiona y dos usuarios nunca comparten registros.
 *
 * <p>El estado lo gestiona {@link IdempotencyFilter} y la tabla se purga con
 * {@link IdempotencyCleanupJob}.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@IdClass(IdempotencyKeyId.class)
@Table(name = "idempotency_keys")
public class IdempotencyKey implements Persistable<IdempotencyKeyId> {

    @Id
    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Id
    @Column(nullable = false, length = 10)
    private String method;

    @Id
    @Column(nullable = false, length = 200)
    private String path;

    @Id
    @Column(name = "idempotency_key", nullable = false, length = 64)
    private String key;

    @Column(name = "request_hash", nullable = false, length = 64)
    private String requestHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private IdempotencyStatus status;

    @Column(name = "response_code")
    private Integer responseCode;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "response_body")
    private String responseBody;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    /**
     * Marca de entidad nueva.
     *
     * <p>La clave primaria la asigna el cliente (usuario, método, ruta y clave), así
     * que Spring Data no puede deducirla y trataría un INSERT como un UPDATE. Esta
     * bandera obliga a usar {@code persist} la primera vez: sin ella, dos peticiones
     * simultáneas harían merge y la segunda no chocaría con el UNIQUE.
     */
    @Transient
    @Builder.Default
    private boolean isNew = true;

    @Override
    public IdempotencyKeyId getId() {
        return new IdempotencyKeyId(userId, method, path, key);
    }

    @Override
    public boolean isNew() {
        return isNew;
    }

    @PostLoad
    @PostPersist
    void markNotNew() {
        this.isNew = false;
    }
}

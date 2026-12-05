package com.afperdomo.bodegatech.common.idempotency;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * Acceso a las claves de idempotencia.
 */
@Repository
public interface IdempotencyKeyRepository extends JpaRepository<IdempotencyKey, IdempotencyKeyId> {

    /**
     * Borra las claves cuya ventana de idempotencia ya venció.
     *
     * @param now instante de referencia
     * @return número de filas eliminadas
     */
    @Modifying
    @Transactional
    @Query("delete from IdempotencyKey k where k.expiresAt < :now")
    int deleteExpired(@Param("now") LocalDateTime now);
}

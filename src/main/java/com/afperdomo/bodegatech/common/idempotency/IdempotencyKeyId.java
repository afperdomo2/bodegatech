package com.afperdomo.bodegatech.common.idempotency;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.UUID;

/**
 * Clave compuesta de {@link IdempotencyKey}: usuario, método, ruta y clave enviada
 * por el cliente.
 *
 * <p>El alcance incluye método y ruta para que una misma clave usada por error en
 * dos endpoints distintos no devuelva la respuesta de la otra operación.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class IdempotencyKeyId implements Serializable {

    private UUID userId;
    private String method;
    private String path;
    private String key;
}

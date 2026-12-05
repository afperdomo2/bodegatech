package com.afperdomo.bodegatech.common.idempotency;

import com.afperdomo.bodegatech.common.exception.InvalidRequestException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.regex.Pattern;

/**
 * Reglas compartidas de la cabecera {@code Idempotency-Key}.
 *
 * <p>La usan el filtro y los controladores para que la validación sea idéntica
 * aunque el endpoint se invoque sin la cadena de seguridad (por ejemplo, en un
 * test de contrato con {@code addFilters = false}).
 */
public final class IdempotencyKeys {

    /** Nombre de la cabecera de entrada y de la marca de respuesta repetida. */
    public static final String HEADER = "Idempotency-Key";

    private static final Pattern VALID_KEY = Pattern.compile("^[A-Za-z0-9._-]{1,64}$");

    private IdempotencyKeys() {
    }

    /**
     * Valida la clave recibida y la devuelve.
     *
     * @param raw valor de la cabecera, puede ser {@code null}
     * @return la clave tal cual llegó
     * @throws InvalidRequestException si falta o no cumple el formato (HTTP 400)
     */
    public static String requireValid(String raw) {
        if (raw == null || !VALID_KEY.matcher(raw).matches()) {
            throw new InvalidRequestException(HEADER,
                    "La cabecera " + HEADER
                            + " es obligatoria y debe cumplir el formato [A-Za-z0-9._-]{1,64}");
        }
        return raw;
    }

    /**
     * Huella de la petición: SHA-256 de método, ruta y cuerpo.
     *
     * <p>Sirve para detectar el mismo identificador con un cuerpo distinto, que
     * sería una operación nueva y no un reintento.
     *
     * @param method verbo HTTP
     * @param path   ruta solicitada
     * @param body   cuerpo crudo recibido
     * @return 64 caracteres hexadecimales
     */
    public static String hash(String method, String path, byte[] body) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            digest.update((method + "\n" + path + "\n").getBytes(StandardCharsets.UTF_8));
            digest.update(body);
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 no disponible", ex);
        }
    }
}

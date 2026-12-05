package com.afperdomo.bodegatech.config;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Obtiene la IP del cliente para los límites de peticiones.
 *
 * <p>Detrás de un proxy o túnel, {@code getRemoteAddr()} devuelve la IP del proxy y todos los
 * clientes compartirían el mismo límite. Por eso se permite leer un header dedicado que el
 * borde sobrescribe (Cloudflare usa {@code CF-Connecting-IP}). No se usa
 * {@code X-Forwarded-For} de forma genérica porque su primera entrada la puede falsificar el
 * cliente; el header configurado debe estar garantizado por el proxy.
 *
 * <p>Si el header no está configurado o llega vacío, se usa la IP del socket.
 */
@Component
@RequiredArgsConstructor
public class ClientIpResolver {

    private final RateLimitProperties properties;

    /**
     * Resuelve la IP del cliente aplicando la estrategia configurada.
     *
     * @param request petición HTTP en curso
     * @return la IP del header configurado o, si no hay, la del socket
     */
    public String resolve(HttpServletRequest request) {
        String header = properties.getClientIpHeader();
        if (header != null && !header.isBlank()) {
            String value = request.getHeader(header.trim());
            if (value != null && !value.isBlank()) {
                // Un solo valor es lo esperado; si llega una lista, el primero es el cliente.
                int comma = value.indexOf(',');
                String candidate = (comma >= 0 ? value.substring(0, comma) : value).trim();
                if (!candidate.isEmpty()) {
                    return candidate;
                }
            }
        }
        return request.getRemoteAddr();
    }
}

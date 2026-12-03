package com.afperdomo.bodegatech.common.observability;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Asigna un identificador de correlación a cada petición HTTP.
 *
 * <p>Reutiliza la cabecera {@value #HEADER_NAME} si el cliente envía un valor válido
 * ({@code [A-Za-z0-9._-]{1,64}}); en caso contrario genera un UUID. El id se publica en el
 * MDC (queda en todas las líneas de log de la petición) y se devuelve en la respuesta.
 *
 * <p>Es solo correlación para diagnóstico: no autentica, no evita duplicados y no sustituye a
 * una clave de idempotencia. Corre antes que Spring Security para que los 401/403 también
 * lleven id. El valor se guarda como atributo de la petición para reutilizarlo en el
 * despacho de error.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestIdFilter extends OncePerRequestFilter {

    /** Cabecera de entrada y salida con el identificador de la petición. */
    public static final String HEADER_NAME = "X-Request-Id";

    /** Clave del MDC usada por el patrón de log ({@code %X{requestId}}). */
    public static final String MDC_KEY = "requestId";

    private static final String ATTRIBUTE_NAME = RequestIdFilter.class.getName() + ".requestId";
    private static final Pattern VALID_ID = Pattern.compile("^[A-Za-z0-9._-]{1,64}$");

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        String requestId = resolveRequestId(request);
        MDC.put(MDC_KEY, requestId);
        response.setHeader(HEADER_NAME, requestId);
        try {
            filterChain.doFilter(request, response);
        } finally {
            MDC.remove(MDC_KEY);
        }
    }

    @Override
    protected boolean shouldNotFilterErrorDispatch() {
        // Reaplica el id en el despacho de error y así los logs del contenedor lo conservan.
        return false;
    }

    private String resolveRequestId(HttpServletRequest request) {
        Object existing = request.getAttribute(ATTRIBUTE_NAME);
        if (existing instanceof String requestId) {
            return requestId;
        }
        String candidate = request.getHeader(HEADER_NAME);
        String requestId = candidate != null && VALID_ID.matcher(candidate).matches()
                ? candidate
                : UUID.randomUUID().toString();
        request.setAttribute(ATTRIBUTE_NAME, requestId);
        return requestId;
    }
}

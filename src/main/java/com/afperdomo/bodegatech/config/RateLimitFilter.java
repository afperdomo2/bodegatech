package com.afperdomo.bodegatech.config;

import com.afperdomo.bodegatech.common.exception.ProblemDetailFactory;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.ConsumptionProbe;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

/**
 * Limita las peticiones por IP a los endpoints públicos de autenticación.
 *
 * <p>Cada combinación de ruta e IP tiene su propio <em>token bucket</em>: {@code POST
 * /api/auth/login} admite {@code app.rate-limit.login-per-minute} peticiones por minuto y
 * {@code POST /api/auth/register} admite {@code register-per-minute}. Al agotarse los tokens
 * responde <strong>429</strong> con {@code Retry-After} en formato RFC 9457, sin llegar al
 * controlador.
 *
 * <p>El filtro se construye y registra <strong>dentro</strong> de la cadena de Spring Security,
 * después de CORS, para que el navegador reciba también las cabeceras CORS en el 429. No es un
 * bean para que Spring Boot no lo registre otra vez en el contenedor de servlets. Los buckets
 * viven en memoria con expiración: es suficiente para una instancia; con varias habría que
 * mover el estado a un almacén compartido.
 */
@Slf4j
public class RateLimitFilter extends OncePerRequestFilter {

    private static final String LOGIN_PATH = "/api/auth/login";
    private static final String REGISTER_PATH = "/api/auth/register";

    /** Tope de buckets en memoria y tiempo sin uso tras el que se descartan. */
    private static final long MAX_BUCKETS = 10_000;
    private static final Duration BUCKET_TTL = Duration.ofMinutes(10);

    private final RateLimitProperties properties;
    private final ClientIpResolver clientIpResolver;
    private final ObjectMapper objectMapper;
    private final Cache<String, Bucket> buckets;

    public RateLimitFilter(RateLimitProperties properties, ClientIpResolver clientIpResolver,
            ObjectMapper objectMapper) {
        this.properties = properties;
        this.clientIpResolver = clientIpResolver;
        this.objectMapper = objectMapper;
        this.buckets = Caffeine.newBuilder()
                .maximumSize(MAX_BUCKETS)
                .expireAfterAccess(BUCKET_TTL)
                .build();
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !"POST".equals(request.getMethod()) || limitFor(request.getRequestURI()) == 0;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {

        if (!properties.isEnabled()) {
            filterChain.doFilter(request, response);
            return;
        }

        String path = request.getRequestURI();
        String clientIp = clientIpResolver.resolve(request);
        Bucket bucket = buckets.get(path + "|" + clientIp,
                key -> newBucket(limitFor(path)));

        ConsumptionProbe probe = bucket.tryConsumeAndReturnRemaining(1);
        if (probe.isConsumed()) {
            filterChain.doFilter(request, response);
            return;
        }

        long retryAfterSeconds = retryAfterSeconds(probe.getNanosToWaitForRefill());
        log.warn("Límite de peticiones superado en {} desde {}; reintento en {} s",
                path, clientIp, retryAfterSeconds);
        writeTooManyRequests(request, response, retryAfterSeconds);
    }

    private int limitFor(String path) {
        return switch (path) {
            case LOGIN_PATH -> properties.getLoginPerMinute();
            case REGISTER_PATH -> properties.getRegisterPerMinute();
            default -> 0;
        };
    }

    private Bucket newBucket(int limitPerMinute) {
        return Bucket.builder()
                .addLimit(limit -> limit
                        .capacity(limitPerMinute)
                        .refillGreedy(limitPerMinute, Duration.ofMinutes(1)))
                .build();
    }

    private void writeTooManyRequests(HttpServletRequest request, HttpServletResponse response,
            long retryAfterSeconds) throws IOException {

        ProblemDetail problem = ProblemDetailFactory.create(
                HttpStatus.TOO_MANY_REQUESTS,
                "too-many-requests",
                "Demasiadas solicitudes",
                "Has hecho demasiados intentos. Espera " + retryAfterSeconds + " segundos.",
                request.getRequestURI());

        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setHeader(HttpHeaders.RETRY_AFTER, Long.toString(retryAfterSeconds));
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        objectMapper.writeValue(response.getOutputStream(), problem);
    }

    private static long retryAfterSeconds(long nanos) {
        return Math.max(1, (nanos + 999_999_999) / 1_000_000_000);
    }
}

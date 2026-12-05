package com.afperdomo.bodegatech.common.idempotency;

import com.afperdomo.bodegatech.common.exception.BusinessException;
import com.afperdomo.bodegatech.module.user.entity.User;
import com.afperdomo.bodegatech.module.user.repository.UserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;
import org.springframework.web.util.ContentCachingResponseWrapper;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Garantiza que reintentar un POST de escritura no repita su efecto.
 *
 * <p>Reserva la clave antes de ejecutar el controlador, guarda la respuesta original
 * y la repite si el cliente vuelve a enviar la misma clave con el mismo cuerpo. Si
 * la misma clave llega con un cuerpo distinto responde {@code 409}, porque sería
 * otra operación. Se registra al final de la cadena de seguridad
 * ({@code addFilterAfter}) para que el usuario ya esté autenticado.
 *
 * <p>Solo actúa sobre los POST de {@link #REQUIRED_PATHS}; el resto de peticiones
 * pasa sin tocar. El estado vive en {@code idempotency_keys}, compartido entre
 * instancias, y lo purga {@link IdempotencyCleanupJob}.
 *
 * <p>Si el proceso muere entre el commit del negocio y el marcado
 * {@code COMPLETED}, la fila queda {@code PROCESSING} hasta {@code expires_at}
 * (5 minutos) y un reintento en esa ventana recibe {@code 409}. Es la ventana de
 * riesgo asumida del diseño con tabla (ver ADR-0033).
 */
@Slf4j
public class IdempotencyFilter extends OncePerRequestFilter {

    /** Marca la respuesta cuando se está repitiendo un POST anterior. */
    public static final String REPLAYED_HEADER = "Idempotency-Replayed";

    /** POST que exigen la cabecera y pasan por el mecanismo. */
    private static final Set<String> REQUIRED_PATHS = Set.of("/api/movements");

    /** Ventana de una ejecución en curso antes de considerarla abandonada. */
    private static final Duration PROCESSING_TTL = Duration.ofMinutes(5);

    /** Ventana en la que se repite la respuesta de una operación completada. */
    private static final Duration COMPLETED_TTL = Duration.ofHours(24);

    private final IdempotencyKeyRepository repository;
    private final UserRepository userRepository;
    private final HandlerExceptionResolver handlerExceptionResolver;
    private final Clock clock;

    public IdempotencyFilter(
            IdempotencyKeyRepository repository,
            UserRepository userRepository,
            @Qualifier("handlerExceptionResolver") HandlerExceptionResolver handlerExceptionResolver,
            Clock clock) {
        this.repository = repository;
        this.userRepository = userRepository;
        this.handlerExceptionResolver = handlerExceptionResolver;
        this.clock = clock;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !"POST".equals(request.getMethod())
                || !REQUIRED_PATHS.contains(request.getRequestURI());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {

        UUID userId;
        String key;
        try {
            userId = currentUserId();
            key = IdempotencyKeys.requireValid(request.getHeader(IdempotencyKeys.HEADER));
        } catch (RuntimeException ex) {
            resolve(request, response, ex);
            return;
        }

        String method = request.getMethod();
        String path = request.getRequestURI();
        byte[] body = request.getInputStream().readAllBytes();
        String hash = IdempotencyKeys.hash(method, path, body);
        IdempotencyKeyId id = new IdempotencyKeyId(userId, method, path, key);

        Optional<IdempotencyKey> existing = repository.findById(id);
        if (existing.isPresent()) {
            IdempotencyKey record = existing.get();
            if (isExpired(record) || record.getStatus() == IdempotencyStatus.FAILED) {
                repository.deleteById(id);
            } else {
                respondFromRecord(record, hash, request, response);
                return;
            }
        }

        IdempotencyKey record = IdempotencyKey.builder()
                .userId(userId)
                .method(method)
                .path(path)
                .key(key)
                .requestHash(hash)
                .status(IdempotencyStatus.PROCESSING)
                .createdAt(LocalDateTime.now(clock))
                .expiresAt(LocalDateTime.now(clock).plus(PROCESSING_TTL))
                .build();

        try {
            repository.saveAndFlush(record);
        } catch (DataIntegrityViolationException conflict) {
            // Otra petición idéntica ganó la carrera; si ya commiteó, se repite su respuesta.
            Optional<IdempotencyKey> winner = repository.findById(id);
            if (winner.isPresent()) {
                respondFromRecord(winner.get(), hash, request, response);
            } else {
                resolve(request, response, new BusinessException("IDEMPOTENCY_IN_PROGRESS",
                        "Hay otra petición idéntica en curso. Reintenta en unos segundos."));
            }
            return;
        }

        CachedBodyRequest wrappedRequest = new CachedBodyRequest(request, body);
        ContentCachingResponseWrapper cachedResponse = new ContentCachingResponseWrapper(response);
        boolean completed = false;
        try {
            filterChain.doFilter(wrappedRequest, cachedResponse);
            completed = true;
        } catch (Exception ex) {
            safeDelete(id);
            throw ex;
        } finally {
            if (completed) {
                persistOutcome(id, record, cachedResponse);
            }
            if (!cachedResponse.isCommitted()) {
                cachedResponse.copyBodyToResponse();
            }
        }
    }

    /**
     * Repite la respuesta guardada o rechaza la clave según el estado del registro.
     */
    private void respondFromRecord(IdempotencyKey record, String hash,
            HttpServletRequest request, HttpServletResponse response) throws IOException {

        if (!record.getRequestHash().equals(hash)) {
            resolve(request, response, new BusinessException("IDEMPOTENCY_KEY_REUSED",
                    "La clave ya se usó con un cuerpo distinto. Usa una clave nueva para una operación nueva."));
            return;
        }

        if (record.getStatus() == IdempotencyStatus.PROCESSING) {
            resolve(request, response, new BusinessException("IDEMPOTENCY_IN_PROGRESS",
                    "Hay otra petición idéntica en curso. Reintenta en unos segundos."));
            return;
        }

        log.info("Repitiendo respuesta idempotente. path={}, status={}", record.getPath(),
                record.getResponseCode());
        response.setStatus(record.getResponseCode());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setHeader(REPLAYED_HEADER, "true");
        if (record.getResponseBody() != null) {
            response.getWriter().write(record.getResponseBody());
        }
    }

    /**
     * Guarda la respuesta para poder repetirla, o libera la clave si el intento falló.
     */
    private void persistOutcome(IdempotencyKeyId id, IdempotencyKey record,
            ContentCachingResponseWrapper response) {

        int status = response.getStatus();
        try {
            if (status >= 200 && status < 300) {
                record.setStatus(IdempotencyStatus.COMPLETED);
                record.setResponseCode(status);
                record.setResponseBody(bodyText(response));
                record.setExpiresAt(LocalDateTime.now(clock).plus(COMPLETED_TTL));
                repository.save(record);
            } else if (status >= 400 && status < 500) {
                // El cliente corregirá la petición: la clave no debe bloquear el siguiente intento.
                repository.deleteById(id);
            } else {
                record.setStatus(IdempotencyStatus.FAILED);
                record.setResponseCode(status);
                record.setResponseBody(bodyText(response));
                record.setExpiresAt(LocalDateTime.now(clock).plus(PROCESSING_TTL));
                repository.save(record);
            }
        } catch (RuntimeException ex) {
            log.error("No se pudo guardar el resultado idempotente. path={}", record.getPath(), ex);
        }
    }

    private void safeDelete(IdempotencyKeyId id) {
        try {
            repository.deleteById(id);
        } catch (RuntimeException ex) {
            log.error("No se pudo liberar la clave de idempotencia {}", id, ex);
        }
    }

    private boolean isExpired(IdempotencyKey record) {
        return record.getExpiresAt().isBefore(LocalDateTime.now(clock));
    }

    private static String bodyText(ContentCachingResponseWrapper response) {
        byte[] bytes = response.getContentAsByteArray();
        return bytes.length == 0 ? null : new String(bytes, StandardCharsets.UTF_8);
    }

    private UUID currentUserId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new AccessDeniedException("Se requiere una sesión para esta operación");
        }
        return userRepository.findByEmailIgnoreCase(authentication.getName())
                .map(User::getId)
                .orElseThrow(() -> new AccessDeniedException("Usuario autenticado no encontrado"));
    }

    private void resolve(HttpServletRequest request, HttpServletResponse response, RuntimeException ex) {
        handlerExceptionResolver.resolveException(request, response, null, ex);
    }

    /**
     * Petición con el cuerpo ya leído, para que el controlador pueda consumirlo
     * después de que el filtro lo leyera para calcular la huella.
     */
    private static final class CachedBodyRequest extends HttpServletRequestWrapper {

        private final byte[] body;

        private CachedBodyRequest(HttpServletRequest request, byte[] body) {
            super(request);
            this.body = body;
        }

        @Override
        public ServletInputStream getInputStream() {
            return new CachedServletInputStream(body);
        }

        @Override
        public BufferedReader getReader() {
            String encoding = getCharacterEncoding();
            Charset charset = encoding != null ? Charset.forName(encoding) : StandardCharsets.UTF_8;
            return new BufferedReader(new InputStreamReader(getInputStream(), charset));
        }

        @Override
        public int getContentLength() {
            return body.length;
        }

        @Override
        public long getContentLengthLong() {
            return body.length;
        }
    }

    private static final class CachedServletInputStream extends ServletInputStream {

        private final ByteArrayInputStream delegate;

        private CachedServletInputStream(byte[] body) {
            this.delegate = new ByteArrayInputStream(body);
        }

        @Override
        public int read() {
            return delegate.read();
        }

        @Override
        public int read(byte[] buffer, int offset, int length) {
            return delegate.read(buffer, offset, length);
        }

        @Override
        public boolean isFinished() {
            return delegate.available() == 0;
        }

        @Override
        public boolean isReady() {
            return true;
        }

        @Override
        public void setReadListener(ReadListener readListener) {
            throw new UnsupportedOperationException("Lectura asíncrona no soportada");
        }
    }
}

package com.afperdomo.bodegatech.common.idempotency;

import com.afperdomo.bodegatech.common.exception.BusinessException;
import com.afperdomo.bodegatech.common.exception.InvalidRequestException;
import com.afperdomo.bodegatech.module.user.entity.User;
import com.afperdomo.bodegatech.module.user.repository.UserRepository;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.servlet.HandlerExceptionResolver;

import java.io.BufferedReader;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Verifica la reserva, la repetición de la respuesta y los rechazos de
 * {@link IdempotencyFilter} sin levantar el contexto de Spring.
 */
class IdempotencyFilterTest {

    private static final UUID USER_ID = UUID.randomUUID();
    private static final String EMAIL = "user@example.com";
    private static final String PATH = "/api/movements";
    private static final String KEY = "3f1a2b4c-5d6e-4f70-8a91-b2c3d4e5f607";
    private static final String BODY = "{\"type\":\"SALE_EXIT\"}";
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 4, 10, 0);

    private IdempotencyKeyRepository repository;
    private UserRepository userRepository;
    private AtomicReference<Exception> resolved;
    private IdempotencyFilter filter;

    @BeforeEach
    void setUp() {
        repository = mock(IdempotencyKeyRepository.class);
        userRepository = mock(UserRepository.class);
        resolved = new AtomicReference<>();

        HandlerExceptionResolver resolver = (request, response, handler, ex) -> {
            resolved.set(ex);
            if (ex instanceof InvalidRequestException) {
                response.setStatus(HttpStatus.BAD_REQUEST.value());
            } else if (ex instanceof BusinessException) {
                response.setStatus(HttpStatus.CONFLICT.value());
            } else if (ex instanceof AccessDeniedException) {
                response.setStatus(HttpStatus.FORBIDDEN.value());
            }
            return null;
        };

        filter = new IdempotencyFilter(repository, userRepository, resolver,
                Clock.fixed(NOW.toInstant(ZoneOffset.UTC), ZoneOffset.UTC));

        User user = User.builder().name("Usuario").email(EMAIL).passwordHash("{bcrypt}hash").build();
        user.setId(USER_ID);
        when(userRepository.findByEmailIgnoreCase(EMAIL)).thenReturn(Optional.of(user));
        when(repository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(repository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(EMAIL, null, List.of()));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void ignoresRequestsThatAreNotTheConfiguredPost() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean chainCalled = new AtomicBoolean(false);

        filter.doFilter(new MockHttpServletRequest("GET", PATH), response,
                (request, result) -> chainCalled.set(true));

        assertThat(chainCalled).isTrue();
        verifyNoInteractions(repository);
    }

    @Test
    void rejectsMissingKeyBeforeExecuting() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean chainCalled = new AtomicBoolean(false);

        filter.doFilter(request(BODY, null), response, (req, res) -> chainCalled.set(true));

        assertThat(resolved.get()).isInstanceOf(InvalidRequestException.class);
        assertThat(response.getStatus()).isEqualTo(400);
        assertThat(chainCalled).isFalse();
        verifyNoInteractions(repository);
    }

    @Test
    void rejectsMalformedKeyBeforeExecuting() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean chainCalled = new AtomicBoolean(false);

        filter.doFilter(request(BODY, "no vale con espacios"), response,
                (req, res) -> chainCalled.set(true));

        assertThat(resolved.get()).isInstanceOf(InvalidRequestException.class);
        assertThat(response.getStatus()).isEqualTo(400);
        assertThat(chainCalled).isFalse();
    }

    @Test
    void rejectsWhenThereIsNoAuthenticatedSession() throws Exception {
        SecurityContextHolder.clearContext();
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request(BODY, KEY), response, (req, res) -> {
        });

        assertThat(resolved.get()).isInstanceOf(AccessDeniedException.class);
        assertThat(response.getStatus()).isEqualTo(403);
        verifyNoInteractions(repository);
    }

    @Test
    void executesAndStoresTheCompletedResponse() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        String created = "{\"success\":true,\"data\":{\"id\":\"1\"}}";
        AtomicBoolean chainCalled = new AtomicBoolean(false);

        filter.doFilter(request(BODY, KEY), response, (req, res) -> {
            chainCalled.set(true);
            ((HttpServletResponse) res).setStatus(HttpStatus.CREATED.value());
            res.setContentType("application/json");
            res.getWriter().write(created);
        });

        assertThat(chainCalled).isTrue();
        assertThat(response.getStatus()).isEqualTo(201);
        assertThat(response.getContentAsString()).isEqualTo(created);

        ArgumentCaptor<IdempotencyKey> captor = ArgumentCaptor.forClass(IdempotencyKey.class);
        verify(repository).save(captor.capture());
        IdempotencyKey stored = captor.getValue();
        assertThat(stored.getStatus()).isEqualTo(IdempotencyStatus.COMPLETED);
        assertThat(stored.getResponseCode()).isEqualTo(201);
        assertThat(stored.getResponseBody()).isEqualTo(created);
        assertThat(stored.getExpiresAt()).isEqualTo(NOW.plusHours(24));
        assertThat(stored.getUserId()).isEqualTo(USER_ID);
        assertThat(stored.getKey()).isEqualTo(KEY);
    }

    @Test
    void letsTheControllerReadTheBodyAfterHashingIt() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicReference<String> read = new AtomicReference<>();

        filter.doFilter(request(BODY, KEY), response, (req, res) -> {
            try (BufferedReader reader = req.getReader()) {
                read.set(reader.readLine());
            }
            ((HttpServletResponse) res).setStatus(HttpStatus.CREATED.value());
        });

        assertThat(read.get()).isEqualTo(BODY);
    }

    @Test
    void deletesTheKeyWhenTheClientGetsA4xx() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request(BODY, KEY), response, (req, res) -> {
            ((HttpServletResponse) res).setStatus(HttpStatus.UNPROCESSABLE_CONTENT.value());
            res.getWriter().write("{\"title\":\"error\"}");
        });

        verify(repository).deleteById(id(KEY));
        verify(repository, never()).save(any());
    }

    @Test
    void marksFailureWhenTheServerErrors() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request(BODY, KEY), response, (req, res) -> {
            ((HttpServletResponse) res).setStatus(HttpStatus.INTERNAL_SERVER_ERROR.value());
            res.getWriter().write("{\"title\":\"boom\"}");
        });

        ArgumentCaptor<IdempotencyKey> captor = ArgumentCaptor.forClass(IdempotencyKey.class);
        verify(repository).save(captor.capture());
        assertThat(captor.getValue().getStatus()).isEqualTo(IdempotencyStatus.FAILED);
        assertThat(captor.getValue().getResponseCode()).isEqualTo(500);
    }

    @Test
    void replaysTheStoredResponseWithoutExecuting() throws Exception {
        IdempotencyKey stored = completed(hash(BODY), 201, "{\"success\":true}", NOW.plusHours(1));
        when(repository.findById(any())).thenReturn(Optional.of(stored));
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean chainCalled = new AtomicBoolean(false);

        filter.doFilter(request(BODY, KEY), response, (req, res) -> chainCalled.set(true));

        assertThat(chainCalled).isFalse();
        assertThat(response.getStatus()).isEqualTo(201);
        assertThat(response.getHeader(IdempotencyFilter.REPLAYED_HEADER)).isEqualTo("true");
        assertThat(response.getContentAsString()).isEqualTo("{\"success\":true}");
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void rejectsAKeyReusedWithAnotherBody() throws Exception {
        IdempotencyKey stored = completed(hash("{\"otro\":true}"), 201, "{}", NOW.plusHours(1));
        when(repository.findById(any())).thenReturn(Optional.of(stored));
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean chainCalled = new AtomicBoolean(false);

        filter.doFilter(request(BODY, KEY), response, (req, res) -> chainCalled.set(true));

        assertThat(chainCalled).isFalse();
        assertThat(response.getStatus()).isEqualTo(409);
        assertThat(((BusinessException) resolved.get()).getCode()).isEqualTo("IDEMPOTENCY_KEY_REUSED");
    }

    @Test
    void rejectsWhileTheOriginalRequestIsProcessing() throws Exception {
        IdempotencyKey stored = IdempotencyKey.builder()
                .userId(USER_ID).method("POST").path(PATH).key(KEY)
                .requestHash(hash(BODY))
                .status(IdempotencyStatus.PROCESSING)
                .createdAt(NOW.minusSeconds(10)).expiresAt(NOW.plusMinutes(5))
                .build();
        when(repository.findById(any())).thenReturn(Optional.of(stored));
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request(BODY, KEY), response, (req, res) -> {
        });

        assertThat(response.getStatus()).isEqualTo(409);
        assertThat(((BusinessException) resolved.get()).getCode()).isEqualTo("IDEMPOTENCY_IN_PROGRESS");
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void retriesWhenTheStoredKeyExpired() throws Exception {
        IdempotencyKey stored = completed(hash(BODY), 201, "{}", NOW.minusMinutes(1));
        when(repository.findById(any())).thenReturn(Optional.of(stored));
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean chainCalled = new AtomicBoolean(false);

        filter.doFilter(request(BODY, KEY), response, (req, res) -> {
            chainCalled.set(true);
            ((HttpServletResponse) res).setStatus(HttpStatus.CREATED.value());
        });

        assertThat(chainCalled).isTrue();
        verify(repository).deleteById(id(KEY));
        verify(repository).saveAndFlush(any());
    }

    @Test
    void retriesWhenTheStoredAttemptFailed() throws Exception {
        IdempotencyKey stored = IdempotencyKey.builder()
                .userId(USER_ID).method("POST").path(PATH).key(KEY)
                .requestHash(hash(BODY))
                .status(IdempotencyStatus.FAILED)
                .responseCode(500).createdAt(NOW.minusMinutes(1)).expiresAt(NOW.plusMinutes(1))
                .build();
        when(repository.findById(any())).thenReturn(Optional.of(stored));
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean chainCalled = new AtomicBoolean(false);

        filter.doFilter(request(BODY, KEY), response, (req, res) -> {
            chainCalled.set(true);
            ((HttpServletResponse) res).setStatus(HttpStatus.CREATED.value());
        });

        assertThat(chainCalled).isTrue();
        verify(repository).deleteById(id(KEY));
    }

    @Test
    void replaysTheWinnerOfAConcurrentIdenticalRequest() throws Exception {
        IdempotencyKey winner = completed(hash(BODY), 201, "{\"ganador\":true}", NOW.plusHours(1));
        when(repository.findById(any())).thenReturn(Optional.empty(), Optional.of(winner));
        when(repository.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("duplicado"));
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean chainCalled = new AtomicBoolean(false);

        filter.doFilter(request(BODY, KEY), response, (req, res) -> chainCalled.set(true));

        assertThat(chainCalled).isFalse();
        assertThat(response.getStatus()).isEqualTo(201);
        assertThat(response.getHeader(IdempotencyFilter.REPLAYED_HEADER)).isEqualTo("true");
        assertThat(response.getContentAsString()).isEqualTo("{\"ganador\":true}");
    }

    @Test
    void reportsInProgressWhenTheConcurrentWinnerHasNotCommitted() throws Exception {
        when(repository.findById(any())).thenReturn(Optional.empty());
        when(repository.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("duplicado"));
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request(BODY, KEY), response, (req, res) -> {
        });

        assertThat(response.getStatus()).isEqualTo(409);
        assertThat(((BusinessException) resolved.get()).getCode()).isEqualTo("IDEMPOTENCY_IN_PROGRESS");
    }

    @Test
    void releasesTheKeyWhenTheChainThrows() {
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertThatThrownBy(() -> filter.doFilter(request(BODY, KEY), response, (req, res) -> {
            throw new IllegalStateException("boom");
        })).isInstanceOf(IllegalStateException.class);

        verify(repository).deleteById(id(KEY));
        verify(repository, never()).save(any());
    }

    @Test
    void storesNoBodyWhenTheResponseIsEmpty() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request(BODY, KEY), response, (req, res) ->
                ((HttpServletResponse) res).setStatus(HttpStatus.NO_CONTENT.value()));

        ArgumentCaptor<IdempotencyKey> captor = ArgumentCaptor.forClass(IdempotencyKey.class);
        verify(repository).save(captor.capture());
        assertThat(captor.getValue().getResponseBody()).isNull();
        assertThat(captor.getValue().getResponseCode()).isEqualTo(204);
    }

    private static MockHttpServletRequest request(String body, String key) {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", PATH);
        request.setContent(body.getBytes(StandardCharsets.UTF_8));
        request.setCharacterEncoding(StandardCharsets.UTF_8.name());
        if (key != null) {
            request.addHeader(IdempotencyKeys.HEADER, key);
        }
        return request;
    }

    private static String hash(String body) {
        return IdempotencyKeys.hash("POST", PATH, body.getBytes(StandardCharsets.UTF_8));
    }

    private static IdempotencyKeyId id(String key) {
        return new IdempotencyKeyId(USER_ID, "POST", PATH, key);
    }

    private static IdempotencyKey completed(String hash, int code, String body, LocalDateTime expiresAt) {
        return IdempotencyKey.builder()
                .userId(USER_ID).method("POST").path(PATH).key(KEY)
                .requestHash(hash)
                .status(IdempotencyStatus.COMPLETED)
                .responseCode(code).responseBody(body)
                .createdAt(NOW.minusMinutes(1)).expiresAt(expiresAt)
                .build();
    }
}

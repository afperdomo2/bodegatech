package com.afperdomo.bodegatech.config;

import com.afperdomo.bodegatech.common.exception.PayloadTooLargeException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.io.BufferedReader;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Verifica que {@link RequestBodyLimitFilter} corte por {@code Content-Length} y, cuando no
 * hay longitud declarada, al leer un cuerpo {@code chunked} que supera el límite.
 */
class RequestBodyLimitFilterTest {

    private final AtomicReference<Exception> resolvedException = new AtomicReference<>();
    private final RequestBodyLimitFilter filter = new RequestBodyLimitFilter(
            (request, response, handler, ex) -> {
                resolvedException.set(ex);
                response.setStatus(HttpStatus.CONTENT_TOO_LARGE.value());
                return null;
            });

    @Test
    void rejectsBodyWhoseContentLengthExceedsTheLimit() throws Exception {
        MockHttpServletRequest request = requestWithContent(
                new byte[(int) RequestBodyLimitFilter.MAX_BODY_BYTES + 1]);
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean chainCalled = new AtomicBoolean(false);

        filter.doFilter(request, response, (req, res) -> chainCalled.set(true));

        assertThat(resolvedException.get()).isInstanceOf(PayloadTooLargeException.class);
        assertThat(response.getStatus()).isEqualTo(HttpStatus.CONTENT_TOO_LARGE.value());
        assertThat(chainCalled).isFalse();
    }

    @Test
    void allowsBodyExactlyAtTheLimit() throws Exception {
        byte[] content = new byte[(int) RequestBodyLimitFilter.MAX_BODY_BYTES];
        MockHttpServletRequest request = requestWithContent(content);
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicReference<byte[]> bodyRead = new AtomicReference<>();

        filter.doFilter(request, response, (req, res) ->
                bodyRead.set(req.getInputStream().readAllBytes()));

        assertThat(resolvedException.get()).isNull();
        assertThat(bodyRead.get()).hasSize(content.length);
    }

    @Test
    void rejectsChunkedBodyWhenTheReadBytesExceedTheLimit() {
        MockHttpServletRequest request = chunkedRequest(
                new byte[(int) RequestBodyLimitFilter.MAX_BODY_BYTES + 1]);
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertThatThrownBy(() -> filter.doFilter(request, response, (req, res) ->
                req.getInputStream().readAllBytes()))
                .isInstanceOf(PayloadTooLargeException.class);
        assertThat(resolvedException.get()).isNull();
    }

    @Test
    void allowsChunkedBodyUnderTheLimit() throws Exception {
        byte[] content = "{\"name\":\"Producto\"}".getBytes(StandardCharsets.UTF_8);
        MockHttpServletRequest request = chunkedRequest(content);
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicReference<byte[]> bodyRead = new AtomicReference<>();

        filter.doFilter(request, response, (req, res) ->
                bodyRead.set(req.getInputStream().readAllBytes()));

        assertThat(bodyRead.get()).isEqualTo(content);
    }

    @Test
    void countsBytesReadThroughTheReader() {
        MockHttpServletRequest request = chunkedRequest(
                new byte[(int) RequestBodyLimitFilter.MAX_BODY_BYTES + 1]);
        request.setCharacterEncoding(StandardCharsets.UTF_8.name());
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertThatThrownBy(() -> filter.doFilter(request, response, (req, res) -> {
            try (BufferedReader reader = req.getReader()) {
                char[] buffer = new char[8192];
                while (reader.read(buffer) != -1) {
                    // Consume hasta que el flujo limitado corte.
                }
            }
        })).isInstanceOf(PayloadTooLargeException.class);
    }

    @Test
    void allowsRequestsWithoutBody() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/products");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean chainCalled = new AtomicBoolean(false);

        filter.doFilter(request, response, (req, res) -> chainCalled.set(true));

        assertThat(resolvedException.get()).isNull();
        assertThat(chainCalled).isTrue();
    }

    private static MockHttpServletRequest requestWithContent(byte[] content) {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/products");
        request.setContent(content);
        return request;
    }

    /**
     * Simula {@code Transfer-Encoding: chunked}: no hay longitud declarada.
     */
    private static MockHttpServletRequest chunkedRequest(byte[] content) {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/products") {
            @Override
            public long getContentLengthLong() {
                return -1;
            }

            @Override
            public int getContentLength() {
                return -1;
            }
        };
        request.setContent(content);
        return request;
    }
}

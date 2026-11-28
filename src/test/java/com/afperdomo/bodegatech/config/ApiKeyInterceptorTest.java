package com.afperdomo.bodegatech.config;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests unitarios de {@link ApiKeyInterceptor}.
 * No usa Mockito: los dobles de servlet vienen de Spring Test.
 */
class ApiKeyInterceptorTest {

    private static final String HEADER = "X-Internal-Api-Key";
    private static final String API_KEY = "secreto-interno";

    private ApiKeyInterceptor interceptor;
    private MockHttpServletRequest request;
    private MockHttpServletResponse response;

    @BeforeEach
    void setUp() {
        interceptor = new ApiKeyInterceptor();
        ReflectionTestUtils.setField(interceptor, "apiKey", API_KEY);
        request = new MockHttpServletRequest();
        response = new MockHttpServletResponse();
    }

    @Test
    void requestWithoutHeaderIsRejected() throws Exception {
        boolean allowed = interceptor.preHandle(request, response, new Object());

        assertThat(allowed).isFalse();
        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(response.getErrorMessage()).isEqualTo("API Key inválida o ausente");
    }

    @Test
    void requestWithWrongHeaderIsRejected() throws Exception {
        request.addHeader(HEADER, "otra-clave");

        boolean allowed = interceptor.preHandle(request, response, new Object());

        assertThat(allowed).isFalse();
        assertThat(response.getStatus()).isEqualTo(403);
    }

    @Test
    void requestWithBlankHeaderIsRejected() throws Exception {
        request.addHeader(HEADER, "   ");

        boolean allowed = interceptor.preHandle(request, response, new Object());

        assertThat(allowed).isFalse();
        assertThat(response.getStatus()).isEqualTo(403);
    }

    @Test
    void requestWithCorrectHeaderIsAllowed() throws Exception {
        request.addHeader(HEADER, API_KEY);

        boolean allowed = interceptor.preHandle(request, response, new Object());

        assertThat(allowed).isTrue();
        assertThat(response.getStatus()).isEqualTo(200);
    }

    @Test
    void headerValueIsCaseSensitive() throws Exception {
        request.addHeader(HEADER, API_KEY.toUpperCase());

        boolean allowed = interceptor.preHandle(request, response, new Object());

        assertThat(allowed).isFalse();
        assertThat(response.getStatus()).isEqualTo(403);
    }
}

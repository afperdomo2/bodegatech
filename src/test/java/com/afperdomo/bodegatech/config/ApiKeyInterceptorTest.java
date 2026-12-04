package com.afperdomo.bodegatech.config;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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
        interceptor = new ApiKeyInterceptor(new ObjectMapper());
        ReflectionTestUtils.setField(interceptor, "apiKey", API_KEY);
        request = new MockHttpServletRequest();
        response = new MockHttpServletResponse();
    }

    @Test
    void requestWithoutHeaderIsRejected() throws Exception {
        boolean allowed = interceptor.preHandle(request, response, new Object());

        assertThat(allowed).isFalse();
        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(response.getContentType())
                .contains(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        assertThat(response.getContentAsString())
                .contains("\"type\":\"https://bodegatech.com/errors/invalid-api-key\"")
                .contains("\"title\":\"API Key inválida\"");
    }

    @Test
    void requestWithWrongHeaderIsRejected() throws Exception {
        request.addHeader(HEADER, "otra-clave");

        boolean allowed = interceptor.preHandle(request, response, new Object());

        assertThat(allowed).isFalse();
        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(response.getContentType())
                .contains(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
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

    @Test
    void emptyHeaderIsRejected() throws Exception {
        request.addHeader(HEADER, "");

        boolean allowed = interceptor.preHandle(request, response, new Object());

        assertThat(allowed).isFalse();
        assertThat(response.getStatus()).isEqualTo(403);
    }

    @Test
    void blankConfiguredKeyFailsAtStartup() {
        ReflectionTestUtils.setField(interceptor, "apiKey", "   ");

        assertThatThrownBy(interceptor::validateConfiguration)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("API_KEY");
    }

    @Test
    void missingConfiguredKeyFailsAtStartup() {
        ReflectionTestUtils.setField(interceptor, "apiKey", null);

        assertThatThrownBy(interceptor::validateConfiguration)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("API_KEY");
    }
}

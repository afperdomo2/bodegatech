package com.afperdomo.bodegatech.config;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import tools.jackson.databind.ObjectMapper;

import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

class RateLimitFilterTest {

    private static final String LOGIN_PATH = "/api/auth/login";
    private static final String REGISTER_PATH = "/api/auth/register";

    private RateLimitProperties properties;
    private RateLimitFilter filter;
    private AtomicInteger chainCalls;

    @BeforeEach
    void setUp() {
        properties = new RateLimitProperties();
        properties.setEnabled(true);
        properties.setLoginPerMinute(2);
        properties.setRegisterPerMinute(1);
        filter = new RateLimitFilter(properties, new ClientIpResolver(properties), new ObjectMapper());
        chainCalls = new AtomicInteger();
    }

    @Test
    void allowsRequestsUpToTheLimit() throws Exception {
        assertThat(post(LOGIN_PATH, "10.0.0.1").getStatus()).isEqualTo(200);
        assertThat(post(LOGIN_PATH, "10.0.0.1").getStatus()).isEqualTo(200);

        assertThat(chainCalls).hasValue(2);
    }

    @Test
    void rejectsRequestsOverTheLimitWithProblemDetailAndRetryAfter() throws Exception {
        post(LOGIN_PATH, "10.0.0.1");
        post(LOGIN_PATH, "10.0.0.1");

        MockHttpServletResponse response = post(LOGIN_PATH, "10.0.0.1");

        assertThat(response.getStatus()).isEqualTo(429);
        assertThat(response.getHeader("Retry-After")).isNotBlank();
        assertThat(Long.parseLong(response.getHeader("Retry-After"))).isGreaterThanOrEqualTo(1);
        assertThat(response.getContentType())
                .contains(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        assertThat(response.getContentAsString())
                .contains("\"type\":\"https://bodegatech.com/errors/too-many-requests\"")
                .contains("\"title\":\"Demasiadas solicitudes\"")
                .contains("\"instance\":\"/api/auth/login\"")
                .contains("Espera");
        assertThat(chainCalls).hasValue(2);
    }

    @Test
    void keepsTheRegisterLimitSeparateFromLogin() throws Exception {
        assertThat(post(REGISTER_PATH, "10.0.0.1").getStatus()).isEqualTo(200);
        assertThat(post(REGISTER_PATH, "10.0.0.1").getStatus()).isEqualTo(429);

        assertThat(post(LOGIN_PATH, "10.0.0.1").getStatus()).isEqualTo(200);
    }

    @Test
    void countsEachIpSeparately() throws Exception {
        post(LOGIN_PATH, "10.0.0.1");
        post(LOGIN_PATH, "10.0.0.1");

        assertThat(post(LOGIN_PATH, "10.0.0.2").getStatus()).isEqualTo(200);
        assertThat(chainCalls).hasValue(3);
    }

    @Test
    void ignoresOtherPathsAndMethods() throws Exception {
        MockHttpServletRequest otherPath = new MockHttpServletRequest("POST", "/api/products");
        otherPath.setRequestURI("/api/products");
        assertThat(doFilter(otherPath).getStatus()).isEqualTo(200);

        MockHttpServletRequest wrongMethod = new MockHttpServletRequest("GET", LOGIN_PATH);
        wrongMethod.setRequestURI(LOGIN_PATH);
        assertThat(doFilter(wrongMethod).getStatus()).isEqualTo(200);

        MockHttpServletRequest preflight = new MockHttpServletRequest("OPTIONS", LOGIN_PATH);
        preflight.setRequestURI(LOGIN_PATH);
        assertThat(doFilter(preflight).getStatus()).isEqualTo(200);

        assertThat(chainCalls).hasValue(3);
    }

    @Test
    void doesNothingWhenDisabled() throws Exception {
        properties.setEnabled(false);

        assertThat(post(LOGIN_PATH, "10.0.0.1").getStatus()).isEqualTo(200);
        assertThat(post(LOGIN_PATH, "10.0.0.1").getStatus()).isEqualTo(200);
        assertThat(post(LOGIN_PATH, "10.0.0.1").getStatus()).isEqualTo(200);

        assertThat(chainCalls).hasValue(3);
    }

    @Test
    void usesConfiguredHeaderToTellClientsApart() throws Exception {
        properties.setClientIpHeader("CF-Connecting-IP");
        post(LOGIN_PATH, "10.0.0.1", "203.0.113.7");
        post(LOGIN_PATH, "10.0.0.1", "203.0.113.7");

        assertThat(post(LOGIN_PATH, "10.0.0.1", "203.0.113.8").getStatus()).isEqualTo(200);
        assertThat(post(LOGIN_PATH, "10.0.0.1", "203.0.113.7").getStatus()).isEqualTo(429);
    }

    private MockHttpServletResponse post(String path, String remoteAddr) throws Exception {
        return post(path, remoteAddr, null);
    }

    private MockHttpServletResponse post(String path, String remoteAddr, String clientIpHeader)
            throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", path);
        request.setRequestURI(path);
        request.setRemoteAddr(remoteAddr);
        if (clientIpHeader != null) {
            request.addHeader("CF-Connecting-IP", clientIpHeader);
        }
        return doFilter(request);
    }

    private MockHttpServletResponse doFilter(MockHttpServletRequest request) throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, (req, res) -> chainCalls.incrementAndGet());
        return response;
    }
}

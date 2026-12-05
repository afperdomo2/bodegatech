package com.afperdomo.bodegatech.config;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;

class ClientIpResolverTest {

    private final RateLimitProperties properties = new RateLimitProperties();
    private final ClientIpResolver resolver = new ClientIpResolver(properties);

    @Test
    void usesConfiguredHeaderWhenPresent() {
        properties.setClientIpHeader("CF-Connecting-IP");
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("10.0.0.1");
        request.addHeader("CF-Connecting-IP", "203.0.113.7");

        assertThat(resolver.resolve(request)).isEqualTo("203.0.113.7");
    }

    @Test
    void takesFirstValueWhenHeaderHasAList() {
        properties.setClientIpHeader("CF-Connecting-IP");
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("CF-Connecting-IP", "203.0.113.7, 10.0.0.9");

        assertThat(resolver.resolve(request)).isEqualTo("203.0.113.7");
    }

    @Test
    void fallsBackToRemoteAddressWhenHeaderIsMissing() {
        properties.setClientIpHeader("CF-Connecting-IP");
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("10.0.0.1");

        assertThat(resolver.resolve(request)).isEqualTo("10.0.0.1");
    }

    @Test
    void fallsBackToRemoteAddressWhenHeaderIsBlank() {
        properties.setClientIpHeader("CF-Connecting-IP");
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("10.0.0.1");
        request.addHeader("CF-Connecting-IP", "   ");

        assertThat(resolver.resolve(request)).isEqualTo("10.0.0.1");
    }

    @Test
    void usesRemoteAddressWhenNoHeaderIsConfigured() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("10.0.0.1");
        request.addHeader("CF-Connecting-IP", "203.0.113.7");

        assertThat(resolver.resolve(request)).isEqualTo("10.0.0.1");
    }
}

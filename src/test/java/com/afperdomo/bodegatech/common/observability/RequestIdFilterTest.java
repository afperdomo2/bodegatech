package com.afperdomo.bodegatech.common.observability;

import jakarta.servlet.ServletException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Verifica que {@link RequestIdFilter} genere o reutilice el id, lo publique en el MDC y en la
 * cabecera, y que siempre limpie el contexto del hilo.
 */
class RequestIdFilterTest {

    private final RequestIdFilter filter = new RequestIdFilter();

    @AfterEach
    void clearMdc() {
        MDC.clear();
    }

    @Test
    void generaUnIdCuandoNoVieneLaCabecera() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/products");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicReference<String> idDuringChain = new AtomicReference<>();

        filter.doFilter(request, response, (req, res) -> idDuringChain.set(MDC.get(RequestIdFilter.MDC_KEY)));

        String header = response.getHeader(RequestIdFilter.HEADER_NAME);
        assertThat(header).isNotBlank();
        assertThatCode(() -> UUID.fromString(header)).doesNotThrowAnyException();
        assertThat(idDuringChain).hasValue(header);
        assertThat(MDC.get(RequestIdFilter.MDC_KEY)).isNull();
    }

    @Test
    void reutilizaLaCabeceraValidaDelCliente() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/products");
        request.addHeader(RequestIdFilter.HEADER_NAME, "prueba-123");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, (req, res) -> {
        });

        assertThat(response.getHeader(RequestIdFilter.HEADER_NAME)).isEqualTo("prueba-123");
    }

    @Test
    void reemplazaUnaCabeceraInvalida() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/products");
        request.addHeader(RequestIdFilter.HEADER_NAME, "abc\ninyectado");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, (req, res) -> {
        });

        String header = response.getHeader(RequestIdFilter.HEADER_NAME);
        assertThat(header).isNotEqualTo("abc\ninyectado");
        assertThatCode(() -> UUID.fromString(header)).doesNotThrowAnyException();
    }

    @Test
    void reemplazaUnaCabeceraDemasiadoLarga() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/products");
        request.addHeader(RequestIdFilter.HEADER_NAME, "x".repeat(65));
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, (req, res) -> {
        });

        assertThat(response.getHeader(RequestIdFilter.HEADER_NAME))
                .isNotEqualTo("x".repeat(65))
                .isNotBlank();
    }

    @Test
    void limpiaElMdcAunqueLaCadenaFalle() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/products");
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertThatThrownBy(() -> filter.doFilter(request, response, (req, res) -> {
            throw new ServletException("fallo simulado");
        })).isInstanceOf(ServletException.class);

        assertThat(MDC.get(RequestIdFilter.MDC_KEY)).isNull();
    }
}

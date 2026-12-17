package com.afperdomo.bodegatech.config;

import com.afperdomo.bodegatech.common.exception.PayloadTooLargeException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;

/**
 * Rechaza peticiones cuyo cuerpo supere {@link #MAX_BODY_BYTES}.
 *
 * <p>Si llega {@code Content-Length}, se compara antes de leer nada. Cuando el cliente usa
 * {@code Transfer-Encoding: chunked} (sin longitud declarada), el flujo de entrada se envuelve
 * y cuenta los bytes leídos; al pasarse lanza {@link PayloadTooLargeException}, que
 * {@code GlobalExceptionHandler} traduce a 413.
 *
 * <p>Corre justo después de {@code RequestIdFilter} y antes de Spring Security: un cuerpo
 * gigante se corta incluso en login/registro, que son públicos.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class RequestBodyLimitFilter extends OncePerRequestFilter {

    /** Tamaño máximo del cuerpo de una petición: 1 MB. */
    public static final long MAX_BODY_BYTES = 1024 * 1024;

    private final HandlerExceptionResolver handlerExceptionResolver;

    public RequestBodyLimitFilter(
            @Qualifier("handlerExceptionResolver") HandlerExceptionResolver handlerExceptionResolver) {
        this.handlerExceptionResolver = handlerExceptionResolver;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {

        if (request.getContentLengthLong() > MAX_BODY_BYTES) {
            handlerExceptionResolver.resolveException(
                    request, response, null, new PayloadTooLargeException(MAX_BODY_BYTES));
            if (!response.isCommitted()) {
                response.setStatus(HttpStatus.CONTENT_TOO_LARGE.value());
            }
            return;
        }

        filterChain.doFilter(new LimitedBodyRequest(request, MAX_BODY_BYTES), response);
    }

    /**
     * Envuelve el request para contar los bytes cuando no hay {@code Content-Length}.
     */
    private static final class LimitedBodyRequest extends HttpServletRequestWrapper {

        private final long maxBytes;

        private LimitedBodyRequest(HttpServletRequest request, long maxBytes) {
            super(request);
            this.maxBytes = maxBytes;
        }

        @Override
        public ServletInputStream getInputStream() throws IOException {
            return new LimitedServletInputStream(super.getInputStream(), maxBytes);
        }

        @Override
        public BufferedReader getReader() throws IOException {
            String encoding = getCharacterEncoding();
            Charset charset = encoding != null ? Charset.forName(encoding) : StandardCharsets.UTF_8;
            return new BufferedReader(new InputStreamReader(getInputStream(), charset));
        }
    }

    /**
     * Flujo de entrada que falla en cuanto el total leído supera el límite.
     */
    private static final class LimitedServletInputStream extends ServletInputStream {

        private final ServletInputStream delegate;
        private final long maxBytes;
        private long bytesRead;

        private LimitedServletInputStream(ServletInputStream delegate, long maxBytes) {
            this.delegate = delegate;
            this.maxBytes = maxBytes;
        }

        @Override
        public int read() throws IOException {
            int value = delegate.read();
            if (value != -1) {
                count(1);
            }
            return value;
        }

        @Override
        public int read(byte[] buffer, int offset, int length) throws IOException {
            int read = delegate.read(buffer, offset, length);
            if (read > 0) {
                count(read);
            }
            return read;
        }

        private void count(int bytes) throws PayloadTooLargeException {
            bytesRead += bytes;
            if (bytesRead > maxBytes) {
                throw new PayloadTooLargeException(maxBytes);
            }
        }

        @Override
        public boolean isFinished() {
            return delegate.isFinished();
        }

        @Override
        public boolean isReady() {
            return delegate.isReady();
        }

        @Override
        public void setReadListener(ReadListener readListener) {
            delegate.setReadListener(readListener);
        }

        @Override
        public void close() throws IOException {
            delegate.close();
        }
    }
}

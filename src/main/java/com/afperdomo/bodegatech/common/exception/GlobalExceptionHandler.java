package com.afperdomo.bodegatech.common.exception;

import tools.jackson.databind.exc.InvalidFormatException;
import tools.jackson.databind.exc.UnrecognizedPropertyException;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Manejador global de excepciones.
 * Las respuestas de error siguen el estándar RFC 9457 (ProblemDetail).
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    // -------------------------------------------------------------------------
    // Helpers privados
    // -------------------------------------------------------------------------

    private ProblemDetail buildProblem(HttpStatus status, String typeSlug,
            String title, String detail, String instance) {
        return ProblemDetailFactory.create(status, typeSlug, title, detail, instance);
    }

    /**
     * Construye un 400 de validación con el mapa de errores por campo.
     */
    private ProblemDetail buildValidationProblem(String instance, Map<String, String> errors) {
        int count = errors.size();
        String detail = "Se encontr" + (count == 1 ? "ó 1 error" : "aron " + count + " errores")
                + " de validación en la solicitud";

        ProblemDetail problem = buildProblem(
                HttpStatus.BAD_REQUEST,
                "validation-error",
                "Errores de validación",
                detail,
                instance
        );
        problem.setProperty("errors", errors);
        return problem;
    }

    private String traducirTipo(Class<?> tipo) {
        if (tipo == Integer.class || tipo == int.class
                || tipo == Long.class || tipo == long.class) return "un número entero";
        if (tipo == BigDecimal.class || tipo == Double.class || tipo == double.class) {
            return "un número decimal";
        }
        if (tipo == Boolean.class || tipo == boolean.class) return "un valor true o false";
        if (tipo == UUID.class) return "un UUID válido";
        if (tipo == LocalDateTime.class) return "una fecha con formato yyyy-MM-ddTHH:mm:ss";
        if (tipo.isEnum()) {
            return "uno de: " + Arrays.stream(tipo.getEnumConstants())
                    .map(e -> ((Enum<?>) e).name())
                    .collect(Collectors.joining(", "));
        }
        return "un valor de tipo " + tipo.getSimpleName();
    }

    /**
     * Verifica si la excepción proviene de SpringDoc y debe ser ignorada.
     */
    private boolean isSpringDocException(Throwable ex) {
        if (ex == null) return false;

        String className = ex.getClass().getName();
        if (className.startsWith("org.springdoc")
                || className.contains("springdoc")
                || className.startsWith("io.swagger")) {
            return true;
        }

        Throwable cause = ex.getCause();
        while (cause != null && cause != ex) {
            String causeClassName = cause.getClass().getName();
            if (causeClassName.startsWith("org.springdoc")
                    || causeClassName.contains("springdoc")
                    || causeClassName.startsWith("io.swagger")) {
                return true;
            }
            cause = cause.getCause();
        }

        return false;
    }

    /**
     * Verifica si el request es para un endpoint de SpringDoc.
     */
    private boolean isSpringDocEndpoint(HttpServletRequest request) {
        String path = request.getRequestURI();
        return path.contains("/docs")
                || path.contains("/swagger-ui")
                || path.contains("/swagger-resources")
                || path.contains("/webjars");
    }

    // -------------------------------------------------------------------------
    // 404 — Recurso no encontrado
    // -------------------------------------------------------------------------

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ProblemDetail> handleResourceNotFound(
            ResourceNotFoundException ex, HttpServletRequest request) {

        ProblemDetail problem = buildProblem(
                HttpStatus.NOT_FOUND,
                "not-found",
                "Recurso no encontrado",
                ex.getMessage(),
                request.getRequestURI()
        );

        log.warn("Recurso no encontrado en {}: {}", request.getRequestURI(), ex.getMessage());
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(problem);
    }

    // -------------------------------------------------------------------------
    // 409 — Conflicto de negocio
    // -------------------------------------------------------------------------

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ProblemDetail> handleBusiness(
            BusinessException ex, HttpServletRequest request) {

        ProblemDetail problem = buildProblem(
                HttpStatus.CONFLICT,
                "conflict",
                "Conflicto de negocio",
                ex.getMessage(),
                request.getRequestURI()
        );

        log.warn("Conflicto de negocio en {}: {}", request.getRequestURI(), ex.getMessage());
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(problem);
    }

    // -------------------------------------------------------------------------
    // 409 — Categoría en uso (tiene productos asignados)
    // -------------------------------------------------------------------------

    @ExceptionHandler(CategoryInUseException.class)
    public ResponseEntity<ProblemDetail> handleCategoryInUse(
            CategoryInUseException ex, HttpServletRequest request) {

        ProblemDetail problem = buildProblem(
                HttpStatus.CONFLICT,
                "category-in-use",
                "Categoría en uso",
                ex.getMessage(),
                request.getRequestURI()
        );
        problem.setProperty("categoryName", ex.getCategoryName());
        problem.setProperty("productCount", ex.getProductCount());

        log.warn("Intento de eliminar categoría en uso en {}: {}", request.getRequestURI(), ex.getMessage());
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(problem);
    }

    // -------------------------------------------------------------------------
    // 409 — Email ya registrado
    // -------------------------------------------------------------------------

    @ExceptionHandler(EmailAlreadyExistsException.class)
    public ResponseEntity<ProblemDetail> handleEmailAlreadyExists(
            EmailAlreadyExistsException ex, HttpServletRequest request) {

        ProblemDetail problem = buildProblem(
                HttpStatus.CONFLICT,
                "email-already-exists",
                "Email ya registrado",
                ex.getMessage(),
                request.getRequestURI()
        );
        problem.setProperty("errors", Map.of("email", ex.getMessage()));

        log.warn("Intento de registro con email duplicado en {}: {}", request.getRequestURI(), ex.getEmail());
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(problem);
    }

    // -------------------------------------------------------------------------
    // 403 — Registro deshabilitado
    // -------------------------------------------------------------------------

    @ExceptionHandler(RegistrationDisabledException.class)
    public ResponseEntity<ProblemDetail> handleRegistrationDisabled(
            RegistrationDisabledException ex, HttpServletRequest request) {

        ProblemDetail problem = buildProblem(
                HttpStatus.FORBIDDEN,
                "registration-disabled",
                "Registro deshabilitado",
                ex.getMessage(),
                request.getRequestURI()
        );

        log.warn("Intento de registro con la funcionalidad deshabilitada en {}", request.getRequestURI());
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(problem);
    }

    // -------------------------------------------------------------------------
    // 401 — Credenciales inválidas
    // -------------------------------------------------------------------------

    @ExceptionHandler(BadCredentialsException.class)
    public ResponseEntity<ProblemDetail> handleBadCredentials(
            BadCredentialsException ex, HttpServletRequest request) {

        ProblemDetail problem = buildProblem(
                HttpStatus.UNAUTHORIZED,
                "invalid-credentials",
                "Credenciales inválidas",
                "Email o contraseña incorrectos",
                request.getRequestURI()
        );

        log.warn("Intento de login fallido en {}", request.getRequestURI());
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(problem);
    }

    // -------------------------------------------------------------------------
    // 429 — Demasiados intentos de login fallidos
    // -------------------------------------------------------------------------

    @ExceptionHandler(AccountLockedException.class)
    public ResponseEntity<ProblemDetail> handleAccountLocked(
            AccountLockedException ex, HttpServletRequest request) {

        ProblemDetail problem = buildProblem(
                HttpStatus.TOO_MANY_REQUESTS,
                "too-many-requests",
                "Demasiadas solicitudes",
                ex.getMessage(),
                request.getRequestURI()
        );

        log.warn("Cuenta bloqueada temporalmente en {}: reintento en {} s",
                request.getRequestURI(), ex.getRetryAfterSeconds());
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header(HttpHeaders.RETRY_AFTER, Long.toString(ex.getRetryAfterSeconds()))
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(problem);
    }

    // -------------------------------------------------------------------------
    // 403 — Cuenta desactivada
    // -------------------------------------------------------------------------

    @ExceptionHandler(DisabledException.class)
    public ResponseEntity<ProblemDetail> handleDisabledAccount(
            DisabledException ex, HttpServletRequest request) {

        ProblemDetail problem = buildProblem(
                HttpStatus.FORBIDDEN,
                "account-disabled",
                "Cuenta desactivada",
                "Tu cuenta está desactivada. Contacta al administrador",
                request.getRequestURI()
        );

        log.warn("Intento de acceso con cuenta desactivada en {}", request.getRequestURI());
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(problem);
    }

    // -------------------------------------------------------------------------
    // 401 — Error de autenticación no cubierto por los anteriores
    // -------------------------------------------------------------------------

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ProblemDetail> handleAuthentication(
            AuthenticationException ex, HttpServletRequest request) {

        ProblemDetail problem = buildProblem(
                HttpStatus.UNAUTHORIZED,
                "unauthorized",
                "No autenticado",
                "Debes iniciar sesión para acceder a este recurso",
                request.getRequestURI()
        );

        log.warn("Error de autenticación en {}: {}", request.getRequestURI(), ex.getMessage());
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(problem);
    }

    // -------------------------------------------------------------------------
    // 403 — Acceso denegado
    // -------------------------------------------------------------------------

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ProblemDetail> handleAccessDenied(
            AccessDeniedException ex, HttpServletRequest request) {

        ProblemDetail problem = buildProblem(
                HttpStatus.FORBIDDEN,
                "forbidden",
                "Acceso denegado",
                "No tienes permisos para realizar esta acción",
                request.getRequestURI()
        );

        log.warn("Acceso denegado en {}: {}", request.getRequestURI(), ex.getMessage());
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(problem);
    }

    // -------------------------------------------------------------------------
    // 500 — Error en generación de SKU
    // -------------------------------------------------------------------------

    @ExceptionHandler(SkuGenerationException.class)
    public ResponseEntity<ProblemDetail> handleSkuGeneration(
            SkuGenerationException ex, HttpServletRequest request) {

        ProblemDetail problem = buildProblem(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "sku-generation-error",
                "Error en generación de SKU",
                ex.getMessage(),
                request.getRequestURI()
        );

        log.error("Error en generación de SKU en {}: {}", request.getRequestURI(), ex.getMessage());
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(problem);
    }

    // -------------------------------------------------------------------------
    // 400 — Errores de validación de campos (@Valid)
    // -------------------------------------------------------------------------

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ProblemDetail> handleValidationErrors(
            MethodArgumentNotValidException ex, HttpServletRequest request) {

        Map<String, String> errors = new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors()
                .forEach(e -> errors.put(e.getField(), e.getDefaultMessage()));

        log.warn("Validación fallida en {}: {}", request.getRequestURI(), errors);
        return ResponseEntity.badRequest()
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(buildValidationProblem(request.getRequestURI(), errors));
    }

    // -------------------------------------------------------------------------
    // 400 — JSON malformado o tipo de campo incorrecto
    // -------------------------------------------------------------------------

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ProblemDetail> handleJsonParseError(
            HttpMessageNotReadableException ex, HttpServletRequest request) {

        // Jackson envuelve el IOException del flujo limitado: no es un JSON malformado.
        PayloadTooLargeException tooLarge = findPayloadTooLarge(ex);
        if (tooLarge != null) {
            return buildPayloadTooLarge(tooLarge, request);
        }

        Map<String, String> errors = new LinkedHashMap<>();
        Throwable causa = ex.getCause();

        if (causa instanceof UnrecognizedPropertyException unknownProperty) {
            errors.put(unknownProperty.getPropertyName(),
                    "Campo desconocido. No forma parte del contrato de la solicitud");
        } else if (causa instanceof InvalidFormatException invalidFormat) {
            Object valorInvalido = invalidFormat.getValue();
            String tipoEsperado = traducirTipo(invalidFormat.getTargetType());
            String mensaje = "Valor '" + valorInvalido + "' inválido. " + tipoEsperado;
            errors.put("type", mensaje);
        } else {
            errors.put("body", "El JSON enviado tiene un formato inválido");
        }

        log.warn("JSON inválido en {}: {}", request.getRequestURI(), errors);
        return ResponseEntity.badRequest()
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(buildValidationProblem(request.getRequestURI(), errors));
    }

    // -------------------------------------------------------------------------
    // 413 — Cuerpo de la petición demasiado grande
    // -------------------------------------------------------------------------

    /**
     * Responde 413 cuando {@code RequestBodyLimitFilter} corta el cuerpo, ya sea por
     * {@code Content-Length} o al leer un cuerpo {@code chunked}.
     */
    @ExceptionHandler(PayloadTooLargeException.class)
    public ResponseEntity<ProblemDetail> handlePayloadTooLarge(
            PayloadTooLargeException ex, HttpServletRequest request) {
        return buildPayloadTooLarge(ex, request);
    }

    private ResponseEntity<ProblemDetail> buildPayloadTooLarge(
            PayloadTooLargeException ex, HttpServletRequest request) {

        ProblemDetail problem = buildProblem(
                HttpStatus.CONTENT_TOO_LARGE,
                "payload-too-large",
                "Cuerpo de la petición demasiado grande",
                ex.getMessage(),
                request.getRequestURI()
        );

        log.warn("Cuerpo de petición demasiado grande en {}: límite {} bytes",
                request.getRequestURI(), ex.getMaxBytes());
        return ResponseEntity.status(HttpStatus.CONTENT_TOO_LARGE)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(problem);
    }

    /**
     * Busca la causa de tamaño dentro de la cadena de excepciones.
     */
    private PayloadTooLargeException findPayloadTooLarge(Throwable ex) {
        Throwable current = ex;
        while (current != null) {
            if (current instanceof PayloadTooLargeException tooLarge) {
                return tooLarge;
            }
            Throwable cause = current.getCause();
            if (cause == current) {
                break;
            }
            current = cause;
        }
        return null;
    }

    // -------------------------------------------------------------------------
    // 400 — Parámetro o campo inválido (validación no Bean Validation)
    // -------------------------------------------------------------------------

    @ExceptionHandler(InvalidRequestException.class)
    public ResponseEntity<ProblemDetail> handleInvalidRequest(
            InvalidRequestException ex, HttpServletRequest request) {

        Map<String, String> errors = new LinkedHashMap<>();
        if (ex.getField() != null) {
            errors.put(ex.getField(), ex.getMessage());
        }

        ProblemDetail problem = errors.isEmpty()
                ? buildProblem(
                        HttpStatus.BAD_REQUEST,
                        "validation-error",
                        "Errores de validación",
                        ex.getMessage(),
                        request.getRequestURI())
                : buildValidationProblem(request.getRequestURI(), errors);

        log.warn("Solicitud inválida en {}: {}", request.getRequestURI(), ex.getMessage());
        return ResponseEntity.badRequest()
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(problem);
    }

    // -------------------------------------------------------------------------
    // 400 — Error de conversión de un parámetro (query o path)
    // -------------------------------------------------------------------------

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ProblemDetail> handleTypeMismatch(
            MethodArgumentTypeMismatchException ex, HttpServletRequest request) {

        String parameter = ex.getName() != null ? ex.getName() : "parámetro";
        String expected = ex.getRequiredType() != null
                ? traducirTipo(ex.getRequiredType())
                : "un valor válido";
        String message = "Valor '" + ex.getValue() + "' inválido. Se esperaba " + expected;

        Map<String, String> errors = new LinkedHashMap<>();
        errors.put(parameter, message);

        log.warn("Conversión fallida en {}: {}", request.getRequestURI(), message);
        return ResponseEntity.badRequest()
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(buildValidationProblem(request.getRequestURI(), errors));
    }

    // -------------------------------------------------------------------------
    // 405 — Método HTTP no permitido
    // -------------------------------------------------------------------------

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ProblemDetail> handleMethodNotSupported(
            HttpRequestMethodNotSupportedException ex, HttpServletRequest request) {

        ProblemDetail problem = buildProblem(
                HttpStatus.METHOD_NOT_ALLOWED,
                "method-not-allowed",
                "Método no permitido",
                "El método " + ex.getMethod() + " no está soportado para esta ruta",
                request.getRequestURI()
        );

        HttpHeaders headers = new HttpHeaders();
        if (ex.getSupportedHttpMethods() != null) {
            headers.setAllow(ex.getSupportedHttpMethods());
        }

        log.warn("Método {} no permitido en {}", ex.getMethod(), request.getRequestURI());
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED)
                .headers(headers)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(problem);
    }

    // -------------------------------------------------------------------------
    // 415 — Content-Type no soportado
    // -------------------------------------------------------------------------

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ProblemDetail> handleUnsupportedMediaType(
            HttpMediaTypeNotSupportedException ex, HttpServletRequest request) {

        String contentType = ex.getContentType() != null ? ex.getContentType().toString() : "desconocido";

        ProblemDetail problem = buildProblem(
                HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                "unsupported-media-type",
                "Tipo de contenido no soportado",
                "El Content-Type '" + contentType + "' no está soportado",
                request.getRequestURI()
        );

        log.warn("Content-Type no soportado en {}: {}", request.getRequestURI(), ex.getContentType());
        return ResponseEntity.status(HttpStatus.UNSUPPORTED_MEDIA_TYPE)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(problem);
    }

    // -------------------------------------------------------------------------
    // 404 — Ruta inexistente
    // -------------------------------------------------------------------------

    /**
     * Una ruta que no corresponde a ningún controlador ni recurso estático.
     *
     * <p>Sin este handler cae en {@link #handleUnexpected} y responde 500 con un log de error,
     * ensuciando la telemetría por cualquier URL inventada. Incluye, por ejemplo,
     * {@code /actuator/**} cuando se pide en el puerto de la API.
     */
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ProblemDetail> handleNoResourceFound(
            NoResourceFoundException ex, HttpServletRequest request) {

        ProblemDetail problem = buildProblem(
                HttpStatus.NOT_FOUND,
                "not-found",
                "Recurso no encontrado",
                "La ruta solicitada no existe",
                request.getRequestURI()
        );

        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(problem);
    }

    // -------------------------------------------------------------------------
    // 500 — Error inesperado
    // -------------------------------------------------------------------------

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ProblemDetail> handleUnexpected(
            Exception ex, HttpServletRequest request) throws Exception {

        // Las excepciones de SpringDoc deben propagarse para que Swagger funcione
        if (isSpringDocException(ex) || isSpringDocEndpoint(request)) {
            throw ex;
        }

        ProblemDetail problem = buildProblem(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "internal-error",
                "Error interno del servidor",
                "Ocurrió un error inesperado. Por favor intente más tarde",
                request.getRequestURI()
        );

        log.error("Error inesperado en {}: {}", request.getRequestURI(), ex.getMessage(), ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(problem);
    }
}

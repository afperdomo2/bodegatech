package com.afperdomo.bodegatech.common.exception;

import com.afperdomo.bodegatech.module.unit.enums.UnitType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springdoc.api.OpenApiResourceNotFoundException;
import org.springdoc.ui.SpringDocUIException;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.mock.http.MockHttpInputMessage;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import org.springframework.core.MethodParameter;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.exc.InvalidFormatException;

import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.params.provider.Arguments.arguments;

/**
 * Tests unitarios de {@link GlobalExceptionHandler}.
 * Se invoca cada handler directamente con un request de Spring Test; sin contexto web.
 */
class GlobalExceptionHandlerTest {

    private static final String BASE_TYPE = "https://bodegatech.com/errors/";

    private GlobalExceptionHandler handler;
    private MockHttpServletRequest request;

    @BeforeEach
    void setUp() {
        handler = new GlobalExceptionHandler();
        request = new MockHttpServletRequest();
        request.setRequestURI("/api/products/123");
    }

    @Test
    void unknownRouteMapsTo404InsteadOf500() {
        request.setRequestURI("/actuator/health");
        NoResourceFoundException ex =
                new NoResourceFoundException(HttpMethod.GET, "actuator/health", "No resource");

        ResponseEntity<ProblemDetail> response = handler.handleNoResourceFound(ex, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON);
        ProblemDetail problem = response.getBody();
        assertThat(problem).isNotNull();
        assertThat(problem.getStatus()).isEqualTo(404);
        assertThat(problem.getType().toString()).isEqualTo(BASE_TYPE + "not-found");
        assertThat(problem.getInstance().toString()).isEqualTo("/actuator/health");
    }

    @Test
    void resourceNotFoundMapsTo404ProblemDetail() {
        UUID id = UUID.randomUUID();

        ResponseEntity<ProblemDetail> response =
                handler.handleResourceNotFound(new ResourceNotFoundException("Producto", id), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON);

        ProblemDetail problem = response.getBody();
        assertThat(problem).isNotNull();
        assertThat(problem.getStatus()).isEqualTo(404);
        assertThat(problem.getType().toString()).isEqualTo(BASE_TYPE + "not-found");
        assertThat(problem.getTitle()).isEqualTo("Recurso no encontrado");
        assertThat(problem.getDetail()).contains(id.toString());
        assertThat(problem.getInstance().toString()).isEqualTo("/api/products/123");
        assertThat(problem.getProperties()).containsKey("timestamp");
    }

    @Test
    void businessExceptionMapsTo409ProblemDetail() {
        ResponseEntity<ProblemDetail> response =
                handler.handleBusiness(new BusinessException("El proveedor no está activo"), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getType().toString()).isEqualTo(BASE_TYPE + "conflict");
        assertThat(response.getBody().getDetail()).isEqualTo("El proveedor no está activo");
    }

    @Test
    void categoryInUseMapsTo409WithBusinessProperties() {
        ResponseEntity<ProblemDetail> response =
                handler.handleCategoryInUse(new CategoryInUseException("Electrónica", 4), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getType().toString()).isEqualTo(BASE_TYPE + "category-in-use");
        assertThat(response.getBody().getProperties())
                .containsEntry("categoryName", "Electrónica")
                .containsEntry("productCount", 4L);
    }

    @Test
    void skuGenerationErrorMapsTo500() {
        ResponseEntity<ProblemDetail> response =
                handler.handleSkuGeneration(new SkuGenerationException("no se pudo generar"), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getType().toString()).isEqualTo(BASE_TYPE + "sku-generation-error");
    }

    @Test
    void singleValidationErrorUsesSingularDetail() throws Exception {
        MethodArgumentNotValidException ex = validationException(
                Map.of("name", "El nombre es obligatorio"));

        ResponseEntity<ProblemDetail> response = handler.handleValidationErrors(ex, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getDetail())
                .isEqualTo("Se encontró 1 error de validación en la solicitud");
        assertThat(response.getBody().getProperties()).containsKey("errors");
    }

    @Test
    void multipleValidationErrorsUsePluralDetailAndExposeFieldMessages() throws Exception {
        MethodArgumentNotValidException ex = validationException(Map.of(
                "name", "El nombre es obligatorio",
                "nit", "El NIT es obligatorio"));

        ResponseEntity<ProblemDetail> response = handler.handleValidationErrors(ex, request);

        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getDetail())
                .isEqualTo("Se encontraron 2 errores de validación en la solicitud");

        @SuppressWarnings("unchecked")
        Map<String, String> errors = (Map<String, String>) response.getBody().getProperties().get("errors");
        assertThat(errors)
                .containsEntry("name", "El nombre es obligatorio")
                .containsEntry("nit", "El NIT es obligatorio");
    }

    @Test
    void unreadableJsonFallsBackToGenericBodyMessage() {
        HttpMessageNotReadableException ex =
                new HttpMessageNotReadableException("JSON roto", new MockHttpInputMessage(new byte[0]));

        ResponseEntity<ProblemDetail> response = handler.handleJsonParseError(ex, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getProperties()).containsKey("errors");

        @SuppressWarnings("unchecked")
        Map<String, String> errors = (Map<String, String>) response.getBody().getProperties().get("errors");
        assertThat(errors).containsEntry("body", "El JSON enviado tiene un formato inválido");
    }

    @Test
    void payloadTooLargeMapsTo413ProblemDetail() {
        ResponseEntity<ProblemDetail> response = handler.handlePayloadTooLarge(
                new PayloadTooLargeException(1024 * 1024), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONTENT_TOO_LARGE);
        assertThat(response.getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getType().toString())
                .isEqualTo(BASE_TYPE + "payload-too-large");
        assertThat(response.getBody().getTitle()).isEqualTo("Cuerpo de la petición demasiado grande");
        assertThat(response.getBody().getDetail()).contains("1 MB");
        assertThat(response.getBody().getInstance().toString()).isEqualTo("/api/products/123");
    }

    @Test
    void jsonParseErrorCausedByPayloadTooLargeMapsTo413() {
        HttpMessageNotReadableException ex = new HttpMessageNotReadableException(
                "I/O error",
                new PayloadTooLargeException(1024 * 1024),
                new MockHttpInputMessage(new byte[0]));

        ResponseEntity<ProblemDetail> response = handler.handleJsonParseError(ex, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONTENT_TOO_LARGE);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getType().toString())
                .isEqualTo(BASE_TYPE + "payload-too-large");
    }

    @Test
    void invalidRequestMapsTo400WithFieldError() {
        ResponseEntity<ProblemDetail> response = handler.handleInvalidRequest(
                new InvalidRequestException("page", "El parámetro 'page' debe ser un entero mayor o igual a 1"),
                request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getType().toString())
                .isEqualTo(BASE_TYPE + "validation-error");
        assertThat(response.getBody().getProperties().get("errors"))
                .isEqualTo(Map.of("page", "El parámetro 'page' debe ser un entero mayor o igual a 1"));
    }

    @Test
    void invalidRequestWithoutFieldUsesTheMessageAsDetail() {
        ResponseEntity<ProblemDetail> response = handler.handleInvalidRequest(
                new InvalidRequestException("La regla de negocio no se cumple"), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getDetail()).isEqualTo("La regla de negocio no se cumple");
        assertThat(response.getBody().getProperties()).doesNotContainKey("errors");
    }

    @Test
    void typeMismatchMapsTo400WithParameterError() throws Exception {
        Method method = DummyController.class.getDeclaredMethod("handle", Object.class);
        MethodArgumentTypeMismatchException ex = new MethodArgumentTypeMismatchException(
                "abc", Integer.class, "page", new MethodParameter(method, 0),
                new NumberFormatException("For input string: abc"));

        ResponseEntity<ProblemDetail> response = handler.handleTypeMismatch(ex, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getType().toString())
                .isEqualTo(BASE_TYPE + "validation-error");
        assertThat(response.getBody().getProperties().get("errors"))
                .isEqualTo(Map.of("page", "Valor 'abc' inválido. Se esperaba un número entero"));
    }

    @Test
    void methodNotSupportedMapsTo405WithAllowHeader() {
        HttpRequestMethodNotSupportedException ex =
                new HttpRequestMethodNotSupportedException("GET", java.util.List.of("POST"));

        ResponseEntity<ProblemDetail> response = handler.handleMethodNotSupported(ex, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.METHOD_NOT_ALLOWED);
        assertThat(response.getHeaders().getAllow()).contains(HttpMethod.POST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getType().toString())
                .isEqualTo(BASE_TYPE + "method-not-allowed");
    }

    @Test
    void unsupportedMediaTypeMapsTo415() {
        HttpMediaTypeNotSupportedException ex = new HttpMediaTypeNotSupportedException(
                MediaType.TEXT_PLAIN, java.util.List.of(MediaType.APPLICATION_JSON));

        ResponseEntity<ProblemDetail> response = handler.handleUnsupportedMediaType(ex, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNSUPPORTED_MEDIA_TYPE);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getType().toString())
                .isEqualTo(BASE_TYPE + "unsupported-media-type");
    }

    @Test
    void unexpectedExceptionMapsTo500WithoutLeakingMessage() throws Exception {
        ResponseEntity<ProblemDetail> response =
                handler.handleUnexpected(new IllegalStateException("detalle interno sensible"), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getType().toString()).isEqualTo(BASE_TYPE + "internal-error");
        assertThat(response.getBody().getDetail())
                .isEqualTo("Ocurrió un error inesperado. Por favor intente más tarde")
                .doesNotContain("sensible");
    }

    @ParameterizedTest
    @MethodSource("invalidTargetTypes")
    void jsonParseErrorTranslatesTargetType(Class<?> targetType, String expectedMessage) {
        InvalidFormatException cause = InvalidFormatException.from(
                new ObjectMapper().createParser("\"X\""), "bad", "X", targetType);
        HttpMessageNotReadableException ex = new HttpMessageNotReadableException(
                "bad", cause, new MockHttpInputMessage(new byte[0]));

        ResponseEntity<ProblemDetail> response = handler.handleJsonParseError(ex, request);

        assertThat(response.getBody()).isNotNull();
        @SuppressWarnings("unchecked")
        Map<String, String> errors = (Map<String, String>) response.getBody().getProperties().get("errors");
        assertThat(errors).containsEntry("type", "Valor 'X' inválido. " + expectedMessage);
    }

    static Stream<Arguments> invalidTargetTypes() {
        return Stream.of(
                arguments(Integer.class, "un número entero"),
                arguments(Long.class, "un número entero"),
                arguments(BigDecimal.class, "un número decimal"),
                arguments(Double.class, "un número decimal"),
                arguments(Boolean.class, "un valor true o false"),
                arguments(LocalDateTime.class, "una fecha con formato yyyy-MM-ddTHH:mm:ss"),
                arguments(UnitType.class, "uno de: " + Arrays.stream(UnitType.values())
                        .map(Enum::name)
                        .collect(Collectors.joining(", "))),
                arguments(String.class, "un valor de tipo String"));
    }

    @Test
    void springDocExceptionIsRethrown() {
        SpringDocUIException ex = new SpringDocUIException("boom", new RuntimeException("root"));

        assertThatThrownBy(() -> handler.handleUnexpected(ex, request)).isSameAs(ex);
    }

    @Test
    void springDocCauseIsRethrown() {
        RuntimeException ex = new RuntimeException("wrapper", new OpenApiResourceNotFoundException("x"));

        assertThatThrownBy(() -> handler.handleUnexpected(ex, request)).isSameAs(ex);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "/docs",
            "/swagger-ui/index.html",
            "/swagger-resources/configuration/ui",
            "/webjars/swagger-ui/index.html"
    })
    void springDocEndpointsRethrowOriginalException(String path) {
        MockHttpServletRequest springDocRequest = new MockHttpServletRequest();
        springDocRequest.setRequestURI(path);

        assertThatThrownBy(() -> handler.handleUnexpected(new IllegalStateException("swagger"), springDocRequest))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("swagger");
    }

    @Test
    void timestampPropertyHasIsoFormat() {
        ResponseEntity<ProblemDetail> response =
                handler.handleResourceNotFound(new ResourceNotFoundException("x"), request);

        assertThat(response.getBody()).isNotNull();
        String timestamp = (String) response.getBody().getProperties().get("timestamp");
        assertThat(timestamp).matches("\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}\\.\\d{3}");
    }

    @Test
    void emailAlreadyExistsMapsTo409WithFieldError() {
        ResponseEntity<ProblemDetail> response = handler.handleEmailAlreadyExists(
                new EmailAlreadyExistsException("ana@example.com"), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getType().toString())
                .isEqualTo(BASE_TYPE + "email-already-exists");
        assertThat(response.getBody().getProperties().get("errors"))
                .isEqualTo(Map.of("email", "Ya existe una cuenta con el email 'ana@example.com'"));
    }

    @Test
    void registrationDisabledMapsTo403() {
        ResponseEntity<ProblemDetail> response = handler.handleRegistrationDisabled(
                new RegistrationDisabledException(), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getType().toString())
                .isEqualTo(BASE_TYPE + "registration-disabled");
    }

    @Test
    void badCredentialsMapsTo401() {
        ResponseEntity<ProblemDetail> response = handler.handleBadCredentials(
                new BadCredentialsException("bad"), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getType().toString())
                .isEqualTo(BASE_TYPE + "invalid-credentials");
        assertThat(response.getBody().getDetail()).isEqualTo("Email o contraseña incorrectos");
    }

    @Test
    void disabledAccountMapsTo403() {
        ResponseEntity<ProblemDetail> response = handler.handleDisabledAccount(
                new DisabledException("disabled"), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getType().toString())
                .isEqualTo(BASE_TYPE + "account-disabled");
    }

    @Test
    void authenticationExceptionMapsTo401() {
        ResponseEntity<ProblemDetail> response = handler.handleAuthentication(
                new InsufficientAuthenticationException("sin sesión"), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getType().toString())
                .isEqualTo(BASE_TYPE + "unauthorized");
    }

    @Test
    void accessDeniedMapsTo403() {
        ResponseEntity<ProblemDetail> response = handler.handleAccessDenied(
                new AccessDeniedException("csrf"), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getType().toString())
                .isEqualTo(BASE_TYPE + "forbidden");
    }

    private MethodArgumentNotValidException validationException(Map<String, String> fieldErrors) throws Exception {
        BeanPropertyBindingResult bindingResult = new BeanPropertyBindingResult(new ValidationTarget(), "request");
        fieldErrors.forEach((field, message) -> bindingResult.rejectValue(field, "Invalid", message));

        Method method = DummyController.class.getDeclaredMethod("handle", Object.class);
        MethodParameter parameter = new MethodParameter(method, 0);
        return new MethodArgumentNotValidException(parameter, bindingResult);
    }

    private static class ValidationTarget {
        private String name;
        private String nit;

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public String getNit() {
            return nit;
        }

        public void setNit(String nit) {
            this.nit = nit;
        }
    }

    private static class DummyController {
        @SuppressWarnings("unused")
        void handle(Object body) {
        }
    }
}

package com.afperdomo.bodegatech.config.openapi;

import com.afperdomo.bodegatech.module.user.enums.UserRole;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.responses.ApiResponses;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import org.junit.jupiter.api.Test;
import org.springframework.web.method.HandlerMethod;

import java.lang.reflect.Method;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests unitarios de {@link ApiAccessOperationCustomizer}.
 */
class ApiAccessOperationCustomizerTest {

    private final ApiAccessOperationCustomizer customizer = new ApiAccessOperationCustomizer();

    @Test
    void addsRolesAtTheEndOfSummaryAndDescription() throws Exception {
        Operation operation = new Operation()
                .operationId("listProducts")
                .summary("Listar todos los productos")
                .description("Obtiene una lista de productos con filtros.")
                .responses(new ApiResponses());

        customizer.customize(operation, handlerMethod("createProduct"));

        assertThat(operation.getSummary()).isEqualTo("Listar todos los productos (🛡️ 📋)");
        assertThat(operation.getDescription())
                .isEqualTo("Obtiene una lista de productos con filtros.\n\n"
                        + "**Roles:** 🛡️ ADMIN · 📋 SUPERVISOR");
        assertThat(operation.getExtensions()).containsEntry("x-roles", List.of("ADMIN", "SUPERVISOR"));
        assertThat(operation.getResponses()).containsKey("403");
    }

    @Test
    void keepsExistingDescriptionAndAppendsRoles() throws Exception {
        Operation operation = new Operation()
                .summary("Consultar")
                .description("Texto original del endpoint.")
                .responses(new ApiResponses());

        customizer.customize(operation, handlerMethod("readAll"));

        assertThat(operation.getDescription()).startsWith("Texto original del endpoint.");
        assertThat(operation.getDescription()).contains("**Roles:**");
    }

    @Test
    void publicEndpointRemovesSecurityAndUsesPublicIcon() throws Exception {
        Operation operation = new Operation()
                .summary("Iniciar sesión")
                .security(List.of(new SecurityRequirement().addList("sessionAuth")))
                .responses(new ApiResponses());

        customizer.customize(operation, handlerMethod("login"));

        assertThat(operation.getSummary()).isEqualTo("Iniciar sesión (🔓)");
        assertThat(operation.getSecurity()).isEmpty();
        assertThat(operation.getDescription()).isEqualTo("**Acceso:** 🔓 Público");
    }

    @Test
    void internalEndpointUsesApiKeySecurity() throws Exception {
        Operation operation = new Operation()
                .summary("Callback")
                .responses(new ApiResponses());

        customizer.customize(operation, handlerMethod("callback"));

        assertThat(operation.getSummary()).isEqualTo("Callback (🔑)");
        assertThat(operation.getSecurity()).hasSize(1);
        assertThat(operation.getSecurity().getFirst().containsKey("internalApiKey")).isTrue();
    }

    @Test
    void authenticatedEndpointUsesSessionIcon() throws Exception {
        Operation operation = new Operation().summary("Mi perfil");

        customizer.customize(operation, handlerMethod("me"));

        assertThat(operation.getSummary()).isEqualTo("Mi perfil (🔐)");
        assertThat(operation.getDescription()).isEqualTo("**Acceso:** 🔐 Cualquier usuario autenticado");
    }

    @Test
    void classLevelAccessAppliesToMethodsWithoutAnnotation() throws Exception {
        Operation operation = new Operation().summary("Listar usuarios").responses(new ApiResponses());

        customizer.customize(operation, handlerMethod("classLevel"));

        assertThat(operation.getSummary()).isEqualTo("Listar usuarios (🛡️)");
    }

    @Test
    void operationWithoutAnnotationIsUnchanged() throws Exception {
        Operation operation = new Operation().summary("Sin acceso").description("Texto");

        customizer.customize(operation, handlerMethod(PlainController.class, "noAccess"));

        assertThat(operation.getSummary()).isEqualTo("Sin acceso");
        assertThat(operation.getDescription()).isEqualTo("Texto");
    }

    private HandlerMethod handlerMethod(String methodName) throws Exception {
        return handlerMethod(TestController.class, methodName);
    }

    private HandlerMethod handlerMethod(Class<?> type, String methodName) throws Exception {
        Method method = type.getDeclaredMethod(methodName);
        return new HandlerMethod(type.getDeclaredConstructor().newInstance(), method);
    }

    @ApiAccess(roles = {UserRole.ADMIN})
    static class TestController {

        @ApiAccess(roles = {UserRole.ADMIN, UserRole.SUPERVISOR})
        void createProduct() {
        }

        @ApiAccess(roles = {UserRole.ADMIN, UserRole.SUPERVISOR, UserRole.OPERADOR, UserRole.CONSULTOR})
        void readAll() {
        }

        @ApiAccess(scope = AccessScope.PUBLIC)
        void login() {
        }

        @ApiAccess(scope = AccessScope.INTERNAL)
        void callback() {
        }

        @ApiAccess(scope = AccessScope.AUTHENTICATED)
        void me() {
        }

        void classLevel() {
        }
    }

    static class PlainController {

        void noAccess() {
        }
    }
}

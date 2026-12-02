package com.afperdomo.bodegatech.config.openapi;

import com.afperdomo.bodegatech.module.user.enums.UserRole;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Añade los roles de {@link ApiAccess} al documento OpenAPI.
 *
 * <p>El título conserva su texto y termina con los iconos entre paréntesis; la
 * descripción conserva el texto original y añade una línea con los roles. También
 * publica la extensión {@code x-roles} y la respuesta {@code 403} en los endpoints
 * restringidos.
 */
@Component
public class ApiAccessOperationCustomizer implements OperationCustomizer {

    private static final Logger log = LoggerFactory.getLogger(ApiAccessOperationCustomizer.class);

    @Override
    public Operation customize(Operation operation, HandlerMethod handlerMethod) {
        ApiAccess access = resolve(handlerMethod);
        if (access == null) {
            return operation;
        }

        return switch (access.scope()) {
            case ROLES -> applyRoles(operation, access.roles());
            case AUTHENTICATED -> applyAccess(operation,
                    RoleDocumentation.AUTHENTICATED_ICON,
                    "**Acceso:** 🔐 Cualquier usuario autenticado");
            case PUBLIC -> applyPublic(operation);
            case INTERNAL -> applyInternal(operation);
        };
    }

    private Operation applyRoles(Operation operation, UserRole[] declaredRoles) {
        if (declaredRoles.length == 0) {
            log.warn("@ApiAccess sin roles en {}; se documenta como autenticado",
                    operation.getOperationId());
            return applyAccess(operation,
                    RoleDocumentation.AUTHENTICATED_ICON,
                    "**Acceso:** 🔐 Cualquier usuario autenticado");
        }

        List<UserRole> roles = Arrays.stream(declaredRoles)
                .distinct()
                .sorted(Comparator.comparingInt(Enum::ordinal))
                .toList();

        String icons = roles.stream()
                .map(RoleDocumentation::icon)
                .collect(Collectors.joining(" "));

        String detail = roles.stream()
                .map(role -> RoleDocumentation.icon(role) + " " + role.name())
                .collect(Collectors.joining(" · "));

        appendIcons(operation, icons);
        appendDescription(operation, "**Roles:** " + detail);
        operation.addExtension("x-roles", roles.stream().map(Enum::name).toList());
        addForbiddenResponse(operation);

        return operation;
    }

    private Operation applyAccess(Operation operation, String icon, String detail) {
        appendIcons(operation, icon);
        appendDescription(operation, detail);
        return operation;
    }

    private Operation applyPublic(Operation operation) {
        appendIcons(operation, RoleDocumentation.PUBLIC_ICON);
        appendDescription(operation, "**Acceso:** 🔓 Público");
        operation.setSecurity(List.of());
        return operation;
    }

    private Operation applyInternal(Operation operation) {
        appendIcons(operation, RoleDocumentation.INTERNAL_ICON);
        appendDescription(operation, "**Acceso:** 🔑 Interno (X-Internal-Api-Key)");
        operation.setSecurity(List.of(new SecurityRequirement().addList("internalApiKey")));
        return operation;
    }

    private void appendIcons(Operation operation, String icons) {
        String summary = operation.getSummary();
        if (summary == null || summary.isBlank()) {
            summary = operation.getOperationId() == null ? "" : operation.getOperationId();
        }
        operation.setSummary(summary.isBlank() ? "(" + icons + ")" : summary + " (" + icons + ")");
    }

    private void appendDescription(Operation operation, String block) {
        String description = operation.getDescription();
        if (description == null || description.isBlank()) {
            operation.setDescription(block);
            return;
        }
        operation.setDescription(description.stripTrailing() + "\n\n" + block);
    }

    private void addForbiddenResponse(Operation operation) {
        if (operation.getResponses() == null) {
            return;
        }
        operation.getResponses().addApiResponse("403",
                new ApiResponse().description("El usuario no tiene el rol requerido"));
    }

    private ApiAccess resolve(HandlerMethod handlerMethod) {
        ApiAccess methodAccess = AnnotatedElementUtils
                .findMergedAnnotation(handlerMethod.getMethod(), ApiAccess.class);
        if (methodAccess != null) {
            return methodAccess;
        }
        return AnnotatedElementUtils.findMergedAnnotation(handlerMethod.getBeanType(), ApiAccess.class);
    }
}

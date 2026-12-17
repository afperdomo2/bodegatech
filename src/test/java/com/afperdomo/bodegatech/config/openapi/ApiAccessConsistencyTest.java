package com.afperdomo.bodegatech.config.openapi;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifica que cada endpoint declara su acceso en {@link ApiAccess} y que los roles
 * documentados coinciden con el {@code @PreAuthorize} que realmente los protege.
 */
class ApiAccessConsistencyTest {

    private static final Pattern HAS_ANY_ROLE = Pattern.compile("hasAnyRole\\(([^)]*)\\)");
    private static final Pattern HAS_ROLE = Pattern.compile("hasRole\\('([^']+)'\\)");
    private static final Pattern QUOTED = Pattern.compile("'([^']+)'");

    @Test
    void everyControllerEndpointDeclaresMatchingAccess() throws Exception {
        var provider = new ClassPathScanningCandidateComponentProvider(false);
        provider.addIncludeFilter(new AnnotationTypeFilter(RestController.class));

        Set<BeanDefinition> controllers = provider.findCandidateComponents(
                "com.afperdomo.bodegatech.module");
        assertThat(controllers).isNotEmpty();

        for (BeanDefinition definition : controllers) {
            Class<?> controller = Class.forName(definition.getBeanClassName());
            for (Method method : controller.getDeclaredMethods()) {
                if (!AnnotatedElementUtils.hasAnnotation(method, RequestMapping.class)) {
                    continue;
                }
                assertAccess(controller, method);
            }
        }
    }

    private void assertAccess(Class<?> controller, Method method) {
        ApiAccess access = AnnotatedElementUtils.findMergedAnnotation(method, ApiAccess.class);
        if (access == null) {
            access = AnnotatedElementUtils.findMergedAnnotation(controller, ApiAccess.class);
        }

        String endpoint = controller.getSimpleName() + "." + method.getName();
        assertThat(access)
                .as("%s debe declarar @ApiAccess", endpoint)
                .isNotNull();

        if (access.scope() != AccessScope.ROLES) {
            return;
        }

        assertThat(access.roles())
                .as("%s declara @ApiAccess(ROLES) sin roles", endpoint)
                .isNotEmpty();

        PreAuthorize preAuthorize = AnnotatedElementUtils.findMergedAnnotation(method, PreAuthorize.class);
        if (preAuthorize == null) {
            preAuthorize = AnnotatedElementUtils.findMergedAnnotation(controller, PreAuthorize.class);
        }
        assertThat(preAuthorize)
                .as("%s declara roles en Swagger pero no tiene @PreAuthorize", endpoint)
                .isNotNull();

        Set<String> enforced = parseRoles(preAuthorize.value());
        Set<String> documented = Arrays.stream(access.roles())
                .map(Enum::name)
                .collect(Collectors.toSet());

        assertThat(enforced)
                .as("%s: @PreAuthorize y @ApiAccess no coinciden", endpoint)
                .containsExactlyInAnyOrderElementsOf(documented);
    }

    private Set<String> parseRoles(String expression) {
        Matcher anyRole = HAS_ANY_ROLE.matcher(expression);
        if (anyRole.find()) {
            Matcher quoted = QUOTED.matcher(anyRole.group(1));
            return quoted.results()
                    .map(result -> result.group(1))
                    .collect(Collectors.toSet());
        }

        Matcher singleRole = HAS_ROLE.matcher(expression);
        assertThat(singleRole.find())
                .as("@PreAuthorize no usa hasRole/hasAnyRole: %s", expression)
                .isTrue();
        return Set.of(singleRole.group(1));
    }
}

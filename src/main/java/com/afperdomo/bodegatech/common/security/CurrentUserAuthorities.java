package com.afperdomo.bodegatech.common.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Consulta los roles del usuario autenticado a partir del {@code SecurityContext}.
 *
 * <p>Se usa para decisiones que no se pueden expresar con {@code @PreAuthorize},
 * como omitir campos sensibles en la respuesta o validar el tipo de un movimiento.
 */
@Component
public class CurrentUserAuthorities {

    /**
     * Indica si el usuario actual tiene al menos uno de los roles indicados.
     *
     * @param roles códigos sin el prefijo {@code ROLE_} (por ejemplo {@code ADMIN})
     * @return {@code true} si tiene alguno; {@code false} sin sesión o sin coincidencia
     */
    public boolean hasAnyRole(String... roles) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            return false;
        }

        Set<String> authorities = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .collect(Collectors.toSet());

        return Arrays.stream(roles)
                .map(role -> "ROLE_" + role)
                .anyMatch(authorities::contains);
    }
}

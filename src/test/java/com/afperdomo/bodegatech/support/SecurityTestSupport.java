package com.afperdomo.bodegatech.support;

import com.afperdomo.bodegatech.module.user.enums.UserRole;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Arrays;

/**
 * Utilidades para fijar el usuario autenticado en tests unitarios que consultan
 * {@code SecurityContextHolder}.
 */
public final class SecurityTestSupport {

    private SecurityTestSupport() {
    }

    /**
     * Autentica un usuario de prueba con los roles indicados.
     *
     * @param roles roles que tendrá el usuario
     */
    public static void authenticate(UserRole... roles) {
        var authorities = Arrays.stream(roles)
                .map(role -> new SimpleGrantedAuthority("ROLE_" + role.name()))
                .toList();
        var authentication = UsernamePasswordAuthenticationToken.authenticated(
                "test@bodegatech.local", "n/a", authorities);
        SecurityContextHolder.getContext().setAuthentication(authentication);
    }

    /** Limpia el contexto de seguridad. */
    public static void clear() {
        SecurityContextHolder.clearContext();
    }
}

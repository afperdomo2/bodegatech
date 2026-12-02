package com.afperdomo.bodegatech.config.openapi;

import com.afperdomo.bodegatech.module.user.enums.UserRole;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Declara el acceso de un endpoint para la documentación OpenAPI.
 *
 * <p>Es la fuente de verdad de los roles que se muestran en Swagger. Debe coincidir
 * con el {@code @PreAuthorize} del mismo método; un test de consistencia lo verifica.
 * Un endpoint sin esta anotación no se documenta con roles y se considera un olvido.
 */
@Documented
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface ApiAccess {

    /** Tipo de acceso al endpoint. */
    AccessScope scope() default AccessScope.ROLES;

    /** Roles permitidos cuando {@link #scope()} es {@link AccessScope#ROLES}. */
    UserRole[] roles() default {};
}

package com.afperdomo.bodegatech.config.openapi;

import com.afperdomo.bodegatech.module.user.enums.UserRole;

import java.util.EnumMap;
import java.util.Map;

/**
 * Iconos y leyenda de roles usados en la documentación OpenAPI.
 */
public final class RoleDocumentation {

    public static final String AUTHENTICATED_ICON = "🔐";
    public static final String PUBLIC_ICON = "🔓";
    public static final String INTERNAL_ICON = "🔑";

    private static final Map<UserRole, String> ICONS = new EnumMap<>(UserRole.class);

    static {
        ICONS.put(UserRole.ADMIN, "🛡️");
        ICONS.put(UserRole.SUPERVISOR, "📋");
        ICONS.put(UserRole.OPERADOR, "📦");
        ICONS.put(UserRole.CONSULTOR, "👁️");
    }

    private RoleDocumentation() {
    }

    /**
     * Devuelve el icono asociado a un rol.
     *
     * @param role rol del sistema
     * @return emoji que lo representa en Swagger
     */
    public static String icon(UserRole role) {
        return ICONS.getOrDefault(role, "❔");
    }

    /**
     * Leyenda Markdown que se añade a la descripción del proyecto en OpenAPI.
     *
     * @return tabla de iconos, roles y alcance
     */
    public static String legendMarkdown() {
        return """

                ### Roles y acceso

                | Icono | Rol | Alcance |
                |---|---|---|
                | 🛡️ | `ADMIN` | Todo, incluida la gestión de usuarios |
                | 📋 | `SUPERVISOR` | Operación, catálogo, reportes y costos; sin usuarios |
                | 📦 | `OPERADOR` | Inventario y movimientos; sin costos, ajustes ni reportes |
                | 👁️ | `CONSULTOR` | Solo lectura, incluidos costos y reportes |
                | 🔐 | Cualquier usuario autenticado | Sin rol específico |
                | 🔓 | Público | Login, registro, health y documentación |
                | 🔑 | Interno | Callback de Lambda con `X-Internal-Api-Key` |

                Los roles se muestran al final del título del endpoint y se detallan en su
                descripción. La extensión `x-roles` contiene los códigos para herramientas.
                """;
    }
}

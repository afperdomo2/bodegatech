package com.afperdomo.bodegatech.config.openapi;

/**
 * Tipos de acceso que puede declarar {@link ApiAccess}.
 */
public enum AccessScope {

    /** Requiere uno o varios roles de {@link ApiAccess#roles()}. */
    ROLES,

    /** Requiere sesión, sin importar el rol. */
    AUTHENTICATED,

    /** No requiere sesión. */
    PUBLIC,

    /** Solo para llamadas máquina a máquina con {@code X-Internal-Api-Key}. */
    INTERNAL
}

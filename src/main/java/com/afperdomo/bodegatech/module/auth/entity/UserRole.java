package com.afperdomo.bodegatech.module.auth.entity;

/**
 * Roles disponibles del sistema.
 * La autorización por rol se implementará en una fase posterior; por ahora
 * el rol forma parte de la identidad y de los authorities de Spring Security.
 */
public enum UserRole {
    ADMIN,
    OPERADOR
}

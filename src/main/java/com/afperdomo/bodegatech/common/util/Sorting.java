package com.afperdomo.bodegatech.common.util;

import org.springframework.data.domain.Sort;

import java.util.Set;

/**
 * Resuelve el ordenamiento de los listados a partir de parámetros de la API.
 */
public final class Sorting {

    private Sorting() {
    }

    /**
     * Construye el {@link Sort} solicitado. Los campos no permitidos caen en
     * {@code createdAt} y el orden se estabiliza con {@code createdAt} como desempate.
     *
     * @param direction     dirección solicitada
     * @param sortBy        campo solicitado
     * @param allowedFields campos permitidos
     * @return ordenamiento seguro para Spring Data
     */
    public static Sort resolve(Sort.Direction direction, String sortBy, Set<String> allowedFields) {
        String field = allowedFields.contains(sortBy) ? sortBy : "createdAt";
        Sort sort = Sort.by(direction, field);
        return "createdAt".equals(field) ? sort : sort.and(Sort.by(Sort.Direction.DESC, "createdAt"));
    }
}

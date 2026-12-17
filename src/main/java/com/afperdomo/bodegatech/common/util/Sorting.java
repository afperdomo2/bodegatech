package com.afperdomo.bodegatech.common.util;

import com.afperdomo.bodegatech.common.exception.InvalidRequestException;
import org.springframework.data.domain.Sort;

import java.util.Set;
import java.util.stream.Collectors;

/**
 * Resuelve el ordenamiento de los listados a partir de parámetros de la API.
 */
public final class Sorting {

    private Sorting() {
    }

    /**
     * Construye el {@link Sort} solicitado. El orden se estabiliza con
     * {@code createdAt} como desempate.
     *
     * @param direction     dirección solicitada
     * @param sortBy        campo solicitado
     * @param allowedFields campos permitidos
     * @return ordenamiento seguro para Spring Data
     * @throws InvalidRequestException si {@code sortBy} no está en {@code allowedFields}
     */
    public static Sort resolve(Sort.Direction direction, String sortBy, Set<String> allowedFields) {
        if (!allowedFields.contains(sortBy)) {
            String allowed = allowedFields.stream().sorted().collect(Collectors.joining(", "));
            throw new InvalidRequestException("sortBy",
                    "El parámetro 'sortBy' debe ser uno de: " + allowed);
        }

        Sort sort = Sort.by(direction, sortBy);
        return "createdAt".equals(sortBy) ? sort : sort.and(Sort.by(Sort.Direction.DESC, "createdAt"));
    }
}

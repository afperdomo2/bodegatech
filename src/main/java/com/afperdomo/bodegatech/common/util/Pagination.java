package com.afperdomo.bodegatech.common.util;

import com.afperdomo.bodegatech.common.exception.InvalidRequestException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

/**
 * Traduce la paginación de la API (1-based) al modelo de Spring Data (0-based).
 */
public final class Pagination {

    public static final int MAX_PAGE_SIZE = 100;

    private Pagination() {
    }

    /**
     * Construye el {@link Pageable} para la página solicitada.
     * La API usa {@code page=1} como primera página; Spring Data usa índice 0.
     *
     * @param page número de página 1-based
     * @param size cantidad de elementos por página
     * @param sort ordenamiento
     * @return pageable equivalente para Spring Data
     * @throws InvalidRequestException si {@code page} es menor que 1 o {@code size}
     *                                 no está entre 1 y {@value #MAX_PAGE_SIZE}
     */
    public static Pageable toPageable(int page, int size, Sort sort) {
        if (page < 1) {
            throw new InvalidRequestException("page",
                    "El parámetro 'page' debe ser un entero mayor o igual a 1");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new InvalidRequestException("size",
                    "El parámetro 'size' debe estar entre 1 y " + MAX_PAGE_SIZE);
        }
        return PageRequest.of(page - 1, size, sort);
    }
}

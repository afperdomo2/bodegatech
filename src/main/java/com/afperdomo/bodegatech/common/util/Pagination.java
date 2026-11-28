package com.afperdomo.bodegatech.common.util;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

/**
 * Traduce la paginación de la API (1-based) al modelo de Spring Data (0-based).
 */
public final class Pagination {

    private Pagination() {
    }

    /**
     * Construye el {@link Pageable} para la página solicitada.
     * La API usa {@code page=1} como primera página; Spring Data usa índice 0.
     * Valores menores que 1 se tratan como la primera página.
     *
     * @param page número de página 1-based
     * @param size cantidad de elementos por página
     * @param sort ordenamiento
     * @return pageable equivalente para Spring Data
     */
    public static Pageable toPageable(int page, int size, Sort sort) {
        return PageRequest.of(Math.max(page - 1, 0), size, sort);
    }
}

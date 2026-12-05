package com.afperdomo.bodegatech.common.specification;

import com.afperdomo.bodegatech.common.exception.InvalidRequestException;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Predicate;

import java.util.Locale;

/**
 * Normaliza búsquedas de texto libre para usarlas en Specifications y JPQL.
 *
 * <p>El patrón que devuelve {@link #pattern(String)} es {@code %termino%} en minúsculas y sin
 * espacios sobrantes. Las consultas deben comparar con {@code LOWER(campo) LIKE :patron}.
 * Si el término es nulo o está en blanco se devuelve {@code null}, de modo que la
 * Specification se comporte como un no-op y no filtre resultados.
 *
 * <p>El término está acotado a {@value #MAX_SEARCH_LENGTH} caracteres: un {@code q} más
 * largo responde 400 con {@code errors.q} en lugar de ejecutar un {@code LIKE} costoso.
 */
public final class TextSearch {

    /** Longitud máxima aceptada para el parámetro de búsqueda {@code q}. */
    public static final int MAX_SEARCH_LENGTH = 200;

    private TextSearch() {
    }

    /**
     * Devuelve el patrón LIKE normalizado o {@code null} cuando no hay término de búsqueda.
     *
     * @param search término de búsqueda; puede ser nulo o estar en blanco
     * @return patrón {@code %termino%} en minúsculas, o {@code null} si no hay término
     * @throws InvalidRequestException si el término supera {@value #MAX_SEARCH_LENGTH} caracteres
     */
    public static String pattern(String search) {
        if (search == null || search.isBlank()) {
            return null;
        }
        if (search.length() > MAX_SEARCH_LENGTH) {
            throw new InvalidRequestException("q",
                    "El parámetro 'q' no puede superar los " + MAX_SEARCH_LENGTH + " caracteres");
        }
        return "%" + search.trim().toLowerCase(Locale.ROOT) + "%";
    }

    /**
     * Compara un campo de texto contra el patrón ignorando mayúsculas.
     */
    public static Predicate likeLower(CriteriaBuilder criteriaBuilder, Expression<String> field, String pattern) {
        return criteriaBuilder.like(criteriaBuilder.lower(field), pattern);
    }
}

package com.afperdomo.bodegatech.common.specification;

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
 */
public final class TextSearch {

    private TextSearch() {
    }

    /**
     * Devuelve el patrón LIKE normalizado o {@code null} cuando no hay término de búsqueda.
     */
    public static String pattern(String search) {
        if (search == null || search.isBlank()) {
            return null;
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

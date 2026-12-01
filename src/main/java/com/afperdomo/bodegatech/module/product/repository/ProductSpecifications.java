package com.afperdomo.bodegatech.module.product.repository;

import com.afperdomo.bodegatech.common.specification.TextSearch;
import com.afperdomo.bodegatech.module.product.entity.Product;
import org.springframework.data.jpa.domain.Specification;

/**
 * Especificaciones para consultas dinámicas del catálogo de productos.
 */
public final class ProductSpecifications {

    private ProductSpecifications() {
    }

    /**
     * Filtra por estado; {@code null} desactiva el filtro y devuelve todos.
     */
    public static Specification<Product> hasActiveStatus(Boolean isActive) {
        return (root, query, criteriaBuilder) -> isActive == null
                ? criteriaBuilder.conjunction()
                : criteriaBuilder.equal(root.get("isActive"), isActive);
    }

    /**
     * Busca por nombre, SKU o código de barras sin distinguir mayúsculas.
     * Un término vacío no filtra.
     */
    public static Specification<Product> matchesSearch(String search) {
        return (root, query, criteriaBuilder) -> {
            String pattern = TextSearch.pattern(search);
            if (pattern == null) {
                return criteriaBuilder.conjunction();
            }
            return criteriaBuilder.or(
                    TextSearch.likeLower(criteriaBuilder, root.get("name"), pattern),
                    TextSearch.likeLower(criteriaBuilder, root.get("sku"), pattern),
                    TextSearch.likeLower(criteriaBuilder, root.get("barcode"), pattern));
        };
    }
}

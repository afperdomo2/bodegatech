package com.afperdomo.bodegatech.module.inventory.repository;

import com.afperdomo.bodegatech.common.specification.TextSearch;
import com.afperdomo.bodegatech.module.inventory.entity.Inventory;
import com.afperdomo.bodegatech.module.product.entity.Product;
import jakarta.persistence.criteria.Path;
import org.springframework.data.jpa.domain.Specification;

import java.util.UUID;

public class InventorySpecifications {

    public static Specification<Inventory> hasWarehouseId(UUID warehouseId) {
        return (root, query, criteriaBuilder) -> {
            if (warehouseId == null) {
                return criteriaBuilder.conjunction();
            }
            return criteriaBuilder.equal(root.get("warehouse").get("id"), warehouseId);
        };
    }

    public static Specification<Inventory> hasProductId(UUID productId) {
        return (root, query, criteriaBuilder) -> {
            if (productId == null) {
                return criteriaBuilder.conjunction();
            }
            return criteriaBuilder.equal(root.get("product").get("id"), productId);
        };
    }

    public static Specification<Inventory> hasLowStock() {
        return (root, query, criteriaBuilder) ->
                criteriaBuilder.lessThanOrEqualTo(root.get("quantity"), root.get("product").get("minStock"));
    }

    /**
     * Busca registros de inventario por nombre, SKU o código de barras del producto.
     * No distingue mayúsculas; un término vacío no filtra.
     */
    public static Specification<Inventory> matchesSearch(String search) {
        return (root, query, criteriaBuilder) -> {
            String pattern = TextSearch.pattern(search);
            if (pattern == null) {
                return criteriaBuilder.conjunction();
            }
            Path<Product> product = root.get("product");
            return criteriaBuilder.or(
                    TextSearch.likeLower(criteriaBuilder, product.get("name"), pattern),
                    TextSearch.likeLower(criteriaBuilder, product.get("sku"), pattern),
                    TextSearch.likeLower(criteriaBuilder, product.get("barcode"), pattern));
        };
    }
}

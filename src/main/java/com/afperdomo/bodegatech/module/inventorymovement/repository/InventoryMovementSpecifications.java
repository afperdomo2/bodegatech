package com.afperdomo.bodegatech.module.inventorymovement.repository;

import com.afperdomo.bodegatech.common.specification.TextSearch;
import com.afperdomo.bodegatech.module.inventorymovement.entity.InventoryMovement;
import com.afperdomo.bodegatech.module.supplier.entity.Supplier;
import com.afperdomo.bodegatech.module.warehouse.entity.Warehouse;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import org.springframework.data.jpa.domain.Specification;

/**
 * Especificaciones para el historial de movimientos de inventario.
 */
public final class InventoryMovementSpecifications {

    private InventoryMovementSpecifications() {
    }

    /**
     * Busca movimientos por documento de referencia, observaciones, bodega (nombre o
     * código) y proveedor (nombre). No distingue mayúsculas; un término vacío no filtra.
     * El proveedor se une con LEFT porque es opcional en el movimiento.
     */
    public static Specification<InventoryMovement> matchesSearch(String search) {
        return (root, query, criteriaBuilder) -> {
            String pattern = TextSearch.pattern(search);
            if (pattern == null) {
                return criteriaBuilder.conjunction();
            }
            Join<InventoryMovement, Warehouse> warehouse = root.join("warehouse", JoinType.LEFT);
            Join<InventoryMovement, Supplier> supplier = root.join("supplier", JoinType.LEFT);
            return criteriaBuilder.or(
                    TextSearch.likeLower(criteriaBuilder, root.get("referenceDocument"), pattern),
                    TextSearch.likeLower(criteriaBuilder, root.get("observations"), pattern),
                    TextSearch.likeLower(criteriaBuilder, warehouse.get("name"), pattern),
                    TextSearch.likeLower(criteriaBuilder, warehouse.get("code"), pattern),
                    TextSearch.likeLower(criteriaBuilder, supplier.get("name"), pattern));
        };
    }
}

package com.afperdomo.bodegatech.module.inventorymovement.repository;

import com.afperdomo.bodegatech.module.inventorymovement.entity.InventoryMovement;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface InventoryMovementRepository extends JpaRepository<InventoryMovement, UUID>,
        JpaSpecificationExecutor<InventoryMovement> {

    /**
     * Listado paginado con bodega y proveedor cargados en la misma consulta.
     * El resumen lee ambos nombres; sin el grafo se ejecuta un select por fila (N+1).
     * El conteo de detalles se resuelve con {@code @BatchSize} en la colección.
     */
    @Override
    @EntityGraph(attributePaths = {"warehouse", "supplier"})
    Page<InventoryMovement> findAll(Specification<InventoryMovement> spec, Pageable pageable);

    @Override
    @EntityGraph(attributePaths = {"warehouse", "supplier"})
    Page<InventoryMovement> findAll(Pageable pageable);

    /**
     * Detalle del movimiento con bodega, proveedor, detalles y producto de cada detalle.
     * Sin el grafo, cada detalle carga su producto con una consulta adicional.
     */
    @Override
    @EntityGraph(attributePaths = {"warehouse", "supplier", "details", "details.product"})
    Optional<InventoryMovement> findById(UUID id);
}

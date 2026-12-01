package com.afperdomo.bodegatech.module.inventory.repository;

import com.afperdomo.bodegatech.module.inventory.entity.Inventory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface InventoryRepository extends JpaRepository<Inventory, UUID>, JpaSpecificationExecutor<Inventory> {

    /**
     * Listado paginado de inventario con producto y bodega cargados en la misma consulta.
     * El mapper del listado lee nombre/SKU del producto y nombre/código de la bodega; sin el
     * grafo, Hibernate dispara dos selects por fila (N+1).
     */
    @Override
    @EntityGraph(attributePaths = {"product", "warehouse"})
    Page<Inventory> findAll(Specification<Inventory> spec, Pageable pageable);

    /**
     * Detalle de inventario con producto y bodega ya cargados.
     */
    @Override
    @EntityGraph(attributePaths = {"product", "warehouse"})
    Optional<Inventory> findById(UUID id);

    @Query("SELECT i FROM Inventory i WHERE i.id = :id")
    Optional<Inventory> findByIdRaw(@Param("id") UUID id);

    @Query("SELECT CASE WHEN COUNT(i) > 0 THEN true ELSE false END FROM Inventory i WHERE i.product.id = :productId AND i.warehouse.id = :warehouseId")
    boolean existsByProductIdAndWarehouseId(@Param("productId") UUID productId, @Param("warehouseId") UUID warehouseId);

    Optional<Inventory> findByProductIdAndWarehouseId(UUID productId, UUID warehouseId);

    /**
     * Obtiene de una sola vez los inventarios de varios productos en una bodega.
     * Se usa al registrar movimientos con múltiples detalles para evitar una consulta por producto.
     */
    List<Inventory> findByWarehouseIdAndProductIdIn(UUID warehouseId, Collection<UUID> productIds);
}

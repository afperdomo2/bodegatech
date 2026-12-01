package com.afperdomo.bodegatech.module.product.repository;

import com.afperdomo.bodegatech.module.product.entity.Product;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

/**
 * Repositorio para la entidad Product.
 * Proporciona operaciones CRUD, consultas personalizadas, validación de SKU y unicidad de barcode.
 */
@Repository
public interface ProductRepository extends JpaRepository<Product, UUID>, SkuValidationRepository,
        JpaSpecificationExecutor<Product> {

    /**
     * Busca un producto por su SKU.
     */
    Optional<Product> findBySku(String sku);

    /**
     * Lista todos los productos con paginación cargando categoría y unidad en la misma consulta.
     * El listado (GET /api/products sin filtro de estado) lee {@code category.name} y
     * {@code unit.abbreviation}; sin el grafo, Hibernate dispara dos selects por fila (N+1).
     */
    @Override
    @EntityGraph(attributePaths = {"category", "unit"})
    Page<Product> findAll(Pageable pageable);

    /**
     * Lista todos los productos activos con paginación, con categoría y unidad ya cargadas.
     */
    @EntityGraph(attributePaths = {"category", "unit"})
    @Query("SELECT p FROM Product p WHERE p.isActive = true")
    Page<Product> findAllActive(Pageable pageable);

    /**
     * Lista todos los productos inactivos con paginación, con categoría y unidad ya cargadas.
     */
    @EntityGraph(attributePaths = {"category", "unit"})
    @Query("SELECT p FROM Product p WHERE p.isActive = false")
    Page<Product> findAllInactive(Pageable pageable);

    /**
     * Listado del catálogo con Specifications (estado y búsqueda de texto).
     * Carga categoría y unidad en la misma consulta para que el mapeo a summary no
     * dispare N+1.
     */
    @Override
    @EntityGraph(attributePaths = {"category", "unit"})
    Page<Product> findAll(Specification<Product> spec, Pageable pageable);

    /**
     * Detalle de producto con categoría, unidad, proveedor e imágenes ya cargados.
     * Evita las cuatro consultas adicionales del mapeo a {@code ProductDetail}.
     */
    @EntityGraph(attributePaths = {"category", "unit", "supplier", "images"})
    @Query("SELECT p FROM Product p WHERE p.id = :id")
    Optional<Product> findDetailById(@Param("id") UUID id);

    /**
     * Cuenta productos por estado.
     */
    @Query("SELECT COUNT(p) FROM Product p WHERE p.isActive = :isActive")
    long countByIsActive(@Param("isActive") Boolean isActive);

    /**
     * Busca un producto activo por su ID.
     */
    @Query("SELECT p FROM Product p WHERE p.id = :id AND p.isActive = true")
    Optional<Product> findByIdActive(@Param("id") UUID id);

    /**
     * Busca productos por categoría (UUID).
     */
    Page<Product> findByCategoryIdAndIsActiveTrue(UUID categoryId, Pageable pageable);

    /**
     * Cuenta productos activos de una categoría.
     * Utilizado para validar si una categoría puede ser eliminada.
     */
    long countByCategoryIdAndIsActiveTrue(UUID categoryId);

    /**
     * Implementación del método de validación de SKU.
     * Verifica si un SKU ya existe en la base de datos.
     *
     * @param sku el código a verificar
     * @return true si el SKU existe, false en caso contrario
     */
    @Override
    default boolean skuExists(String sku) {
        return findBySku(sku).isPresent();
    }

    /**
     * Busca un producto activo por su código de barras.
     * Utilizado para validar unicidad al crear un producto.
     */
    Optional<Product> findByBarcodeAndIsActiveTrue(String barcode);

    /**
     * Busca un producto activo con el barcode dado, excluyendo un ID específico.
     * Utilizado para validar unicidad al actualizar un producto.
     */
    @Query("SELECT p FROM Product p WHERE p.barcode = :barcode AND p.isActive = true AND p.id <> :excludeId")
    Optional<Product> findByBarcodeExcluding(@Param("barcode") String barcode, @Param("excludeId") UUID excludeId);
}

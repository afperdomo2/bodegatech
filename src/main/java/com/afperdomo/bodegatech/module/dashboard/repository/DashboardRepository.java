package com.afperdomo.bodegatech.module.dashboard.repository;

import com.afperdomo.bodegatech.module.inventorymovement.entity.InventoryMovement;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Consultas agregadas de solo lectura para el dashboard.
 *
 * <p>Vive en el módulo {@code dashboard} para que el resto de módulos no conozca
 * las necesidades del resumen. Todas las consultas son SQL nativo porque agregan
 * por fecha, combinan tablas de varios dominios y usan {@code FILTER}, que JPQL
 * no expresa. El tipo de dominio ({@link InventoryMovement}) solo satisface el
 * contrato de Spring Data; ninguna consulta mapea una entidad completa.
 *
 * <p>Los alias van entre comillas para conservar el camelCase: PostgreSQL
 * convierte a minúsculas los alias sin comillas y la proyección no los encontraría.
 */
public interface DashboardRepository extends Repository<InventoryMovement, UUID> {

    /**
     * Valor, stock bajo y sin existencias en una sola pasada sobre el inventario.
     *
     * @return agregados del inventario; nunca {@code null} (agregado sin GROUP BY)
     */
    @Query(value = """
            SELECT COALESCE(SUM(i.quantity * p.cost_price), 0)             AS "inventoryValue",
                   COUNT(*) FILTER (WHERE i.quantity <= p.min_stock)        AS "lowStockCount",
                   COUNT(*) FILTER (WHERE i.quantity <= 0)                  AS "criticalStockCount"
            FROM inventories i
            JOIN products p ON p.id = i.product_id
            """, nativeQuery = true)
    InventoryAggregates findInventoryAggregates();

    /**
     * Bodegas activas e inactivas.
     *
     * @return conteos por estado; nunca {@code null}
     */
    @Query(value = """
            SELECT COUNT(*) FILTER (WHERE is_active)      AS "activeWarehouses",
                   COUNT(*) FILTER (WHERE NOT is_active)  AS "inactiveWarehouses"
            FROM warehouses
            """, nativeQuery = true)
    WarehouseAggregates countWarehouses();

    /**
     * Unidades de entrada y salida por día desde la fecha indicada.
     *
     * @param from        inicio del rango (inclusive)
     * @param entryTypes  tipos de movimiento que suman stock
     * @return días con actividad, ordenados del más antiguo al más reciente
     */
    @Query(value = """
            SELECT m.created_at::date                                                AS "day",
                   COALESCE(SUM(d.quantity) FILTER (WHERE m.type IN (:entryTypes)), 0) AS "entries",
                   COALESCE(SUM(d.quantity) FILTER (WHERE m.type NOT IN (:entryTypes)), 0) AS "exits"
            FROM inventory_movements m
            JOIN movement_details d ON d.movement_id = m.id
            WHERE m.created_at >= :from
            GROUP BY m.created_at::date
            ORDER BY 1
            """, nativeQuery = true)
    List<DailyMovement> findDailyMovements(
            @Param("from") LocalDateTime from,
            @Param("entryTypes") List<String> entryTypes);

    /**
     * Cantidad de movimientos creados en un intervalo semiabierto.
     *
     * @param from inicio inclusive
     * @param to   fin exclusivo
     * @return total de movimientos
     */
    @Query(value = """
            SELECT COUNT(*)
            FROM inventory_movements
            WHERE created_at >= :from AND created_at < :to
            """, nativeQuery = true)
    long countMovementsBetween(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    /**
     * Últimos movimientos con el total de unidades y líneas.
     *
     * @param limit cantidad máxima de movimientos
     * @return movimientos ordenados del más reciente al más antiguo
     */
    @Query(value = """
            SELECT m.id                     AS "id",
                   m.type                   AS "type",
                   w.name                   AS "warehouseName",
                   COALESCE(SUM(d.quantity), 0) AS "units",
                   COUNT(d.id)              AS "itemCount",
                   m.created_at             AS "occurredAt"
            FROM inventory_movements m
            JOIN warehouses w ON w.id = m.warehouse_id
            LEFT JOIN movement_details d ON d.movement_id = m.id
            GROUP BY m.id, m.type, w.name, m.created_at
            ORDER BY m.created_at DESC
            LIMIT :limit
            """, nativeQuery = true)
    List<RecentMovement> findRecentMovements(@Param("limit") int limit);

    /** Agregados de inventario y catálogo. */
    interface InventoryAggregates {
        BigDecimal getInventoryValue();

        Long getLowStockCount();

        Long getCriticalStockCount();
    }

    /** Conteos de bodegas por estado. */
    interface WarehouseAggregates {
        Long getActiveWarehouses();

        Long getInactiveWarehouses();
    }

    /** Unidades movidas en un día. */
    interface DailyMovement {
        LocalDate getDay();

        BigDecimal getEntries();

        BigDecimal getExits();
    }

    /** Fila de la actividad reciente. */
    interface RecentMovement {
        UUID getId();

        String getType();

        String getWarehouseName();

        BigDecimal getUnits();

        Long getItemCount();

        LocalDateTime getOccurredAt();
    }
}

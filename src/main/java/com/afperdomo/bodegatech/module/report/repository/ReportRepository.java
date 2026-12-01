package com.afperdomo.bodegatech.module.report.repository;

import com.afperdomo.bodegatech.module.inventorymovement.entity.InventoryMovement;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Consultas agregadas de solo lectura para los reportes operativos.
 *
 * <p>Todas son SQL nativo porque comparan el periodo actual con el anterior
 * usando {@code FILTER}, agrupan por fecha y ordenan agregados dentro de
 * subconsultas. Las ventanas son semiabiertas ({@code [from, to)}) y el tipo
 * de movimiento se recibe desde el servicio para no duplicar la clasificación
 * entrada/salida.
 *
 * <p>Los alias van entre comillas para conservar el camelCase: PostgreSQL
 * convierte a minúsculas los alias sin comillas y la proyección no los
 * encontraría.
 */
public interface ReportRepository extends Repository<InventoryMovement, UUID> {

    /**
     * Unidades de salida del periodo actual y del anterior en una sola pasada.
     *
     * @param from         inicio del periodo actual (inclusive)
     * @param previousFrom inicio del periodo anterior (inclusive)
     * @param to           fin del periodo actual (exclusivo)
     * @param exitTypes    tipos de movimiento que restan stock
     * @return volumen actual y previo; nunca {@code null}
     */
    @Query(value = """
            SELECT COALESCE(SUM(d.quantity) FILTER (WHERE m.created_at >= :from), 0) AS "current",
                   COALESCE(SUM(d.quantity) FILTER (WHERE m.created_at < :from), 0)  AS "previous"
            FROM movement_details d
            JOIN inventory_movements m ON m.id = d.movement_id
            WHERE m.type IN (:exitTypes)
              AND m.created_at >= :previousFrom
              AND m.created_at < :to
            """, nativeQuery = true)
    PeriodComparison findExitVolume(
            @Param("from") LocalDateTime from,
            @Param("previousFrom") LocalDateTime previousFrom,
            @Param("to") LocalDateTime to,
            @Param("exitTypes") List<String> exitTypes);

    /**
     * Productos distintos que quedaron sin stock en el periodo actual y en el anterior.
     *
     * @param from         inicio del periodo actual (inclusive)
     * @param previousFrom inicio del periodo anterior (inclusive)
     * @param to           fin del periodo actual (exclusivo)
     * @return conteos de rupturas; nunca {@code null}
     */
    @Query(value = """
            SELECT COUNT(DISTINCT d.product_id) FILTER (WHERE m.created_at >= :from) AS "current",
                   COUNT(DISTINCT d.product_id) FILTER (WHERE m.created_at < :from)  AS "previous"
            FROM movement_details d
            JOIN inventory_movements m ON m.id = d.movement_id
            WHERE d.current_stock <= 0
              AND m.created_at >= :previousFrom
              AND m.created_at < :to
            """, nativeQuery = true)
    CountComparison findStockoutIncidents(
            @Param("from") LocalDateTime from,
            @Param("previousFrom") LocalDateTime previousFrom,
            @Param("to") LocalDateTime to);

    /**
     * Stock total actual, denominador de la tasa de rotación.
     *
     * @return suma de cantidades del inventario; 0 si está vacío
     */
    @Query(value = "SELECT COALESCE(SUM(quantity), 0) FROM inventories", nativeQuery = true)
    BigDecimal findTotalStock();

    /**
     * Unidades de entrada y salida agrupadas por día o por semana.
     *
     * @param from        inicio del rango (inclusive)
     * @param to          fin del rango (exclusivo)
     * @param bucket      {@code day} o {@code week} (argumento de {@code date_trunc})
     * @param entryTypes  tipos que suman stock
     * @param exitTypes   tipos que restan stock
     * @return puntos ordenados cronológicamente
     */
    @Query(value = """
            SELECT date_trunc(:bucket, m.created_at)::date                          AS "periodStart",
                   COALESCE(SUM(d.quantity) FILTER (WHERE m.type IN (:entryTypes)), 0) AS "entries",
                   COALESCE(SUM(d.quantity) FILTER (WHERE m.type IN (:exitTypes)), 0)  AS "exits"
            FROM inventory_movements m
            JOIN movement_details d ON d.movement_id = m.id
            WHERE m.created_at >= :from
              AND m.created_at < :to
            GROUP BY 1
            ORDER BY 1
            """, nativeQuery = true)
    List<SeriesPoint> findSeries(
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to,
            @Param("bucket") String bucket,
            @Param("entryTypes") List<String> entryTypes,
            @Param("exitTypes") List<String> exitTypes);

    /**
     * Top de productos por unidades de salida, con las del periodo anterior
     * para calcular la tendencia.
     *
     * @param from         inicio del periodo actual (inclusive)
     * @param previousFrom inicio del periodo anterior (inclusive)
     * @param to           fin del periodo actual (exclusivo)
     * @param exitTypes    tipos que restan stock
     * @param limit        tamaño del ranking
     * @return filas ordenadas por unidades del periodo actual
     */
    @Query(value = """
            SELECT p.sku                                                                     AS "sku",
                   p.name                                                                    AS "name",
                   COALESCE(SUM(d.quantity) FILTER (WHERE m.created_at >= :from), 0)         AS "units",
                   COALESCE(SUM(d.quantity) FILTER (WHERE m.created_at < :from), 0)          AS "previousUnits"
            FROM movement_details d
            JOIN inventory_movements m ON m.id = d.movement_id
            JOIN products p ON p.id = d.product_id
            WHERE m.type IN (:exitTypes)
              AND m.created_at >= :previousFrom
              AND m.created_at < :to
            GROUP BY p.sku, p.name
            HAVING COALESCE(SUM(d.quantity) FILTER (WHERE m.created_at >= :from), 0) > 0
            ORDER BY 3 DESC
            LIMIT :limit
            """, nativeQuery = true)
    List<TopProductRow> findTopProducts(
            @Param("from") LocalDateTime from,
            @Param("previousFrom") LocalDateTime previousFrom,
            @Param("to") LocalDateTime to,
            @Param("exitTypes") List<String> exitTypes,
            @Param("limit") int limit);

    /** Valor del periodo actual y del anterior. */
    interface PeriodComparison {
        BigDecimal getCurrent();

        BigDecimal getPrevious();
    }

    /** Conteo del periodo actual y del anterior. */
    interface CountComparison {
        Long getCurrent();

        Long getPrevious();
    }

    /** Punto de la serie temporal. */
    interface SeriesPoint {
        java.time.LocalDate getPeriodStart();

        BigDecimal getEntries();

        BigDecimal getExits();
    }

    /** Fila del ranking de productos. */
    interface TopProductRow {
        String getSku();

        String getName();

        BigDecimal getUnits();

        BigDecimal getPreviousUnits();
    }
}

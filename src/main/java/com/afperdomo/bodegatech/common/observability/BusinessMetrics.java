package com.afperdomo.bodegatech.common.observability;

import com.afperdomo.bodegatech.module.inventory.repository.InventoryRepository;
import com.afperdomo.bodegatech.module.inventory.repository.InventorySpecifications;
import com.afperdomo.bodegatech.module.inventorymovement.entity.MovementType;
import com.afperdomo.bodegatech.module.product.entity.ImageStatus;
import com.afperdomo.bodegatech.module.product.repository.ProductImageRepository;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicLong;

/**
 * Métricas de negocio expuestas a Prometheus.
 *
 * <p>El contador de movimientos se incrementa al crear uno y lleva el tipo como etiqueta
 * (seis valores fijos). Los gauges se refrescan cada minuto con dos consultas de conteo, en
 * lugar de consultar en cada scrape: si la base de datos falla, el scrape no se rompe y se
 * conserva el último valor conocido.
 */
@Slf4j
@Component
public class BusinessMetrics {

    static final String MOVEMENTS = "bodegatech.inventory.movements";
    static final String LOW_STOCK = "bodegatech.inventory.low_stock";
    static final String PROCESSING_IMAGES = "bodegatech.product_images.processing";

    private final MeterRegistry registry;
    private final InventoryRepository inventoryRepository;
    private final ProductImageRepository productImageRepository;
    private final AtomicLong lowStock = new AtomicLong();
    private final AtomicLong processingImages = new AtomicLong();

    public BusinessMetrics(MeterRegistry registry,
            InventoryRepository inventoryRepository,
            ProductImageRepository productImageRepository) {
        this.registry = registry;
        this.inventoryRepository = inventoryRepository;
        this.productImageRepository = productImageRepository;

        Gauge.builder(LOW_STOCK, lowStock, AtomicLong::doubleValue)
                .description("Registros de inventario con cantidad en o por debajo del stock mínimo")
                .register(registry);
        Gauge.builder(PROCESSING_IMAGES, processingImages, AtomicLong::doubleValue)
                .description("Imágenes de producto en estado PROCESSING")
                .register(registry);

        // Se registran en 0 para que el panel muestre las seis líneas desde el arranque,
        // aunque todavía no se haya creado ningún movimiento.
        for (MovementType type : MovementType.values()) {
            registry.counter(MOVEMENTS, "type", type.name());
        }
    }

    /**
     * Incrementa el contador de movimientos creados, etiquetado por tipo.
     *
     * @param type tipo de movimiento recién persistido
     */
    public void movementCreated(MovementType type) {
        registry.counter(MOVEMENTS, "type", type.name()).increment();
    }

    /**
     * Refresca los gauges desde la base de datos.
     *
     * <p>Un fallo de BD se registra como warning y conserva el último valor conocido; el
     * endpoint de métricas sigue respondiendo.
     */
    @Scheduled(fixedDelay = 60_000)
    public void refreshGauges() {
        try {
            lowStock.set(inventoryRepository.count(InventorySpecifications.hasLowStock()));
            processingImages.set(productImageRepository.countByStatus(ImageStatus.PROCESSING));
        } catch (RuntimeException ex) {
            log.warn("No se pudieron refrescar las métricas de negocio: {}", ex.getMessage());
        }
    }
}

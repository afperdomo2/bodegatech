package com.afperdomo.bodegatech.common.observability;

import com.afperdomo.bodegatech.module.inventory.repository.InventoryRepository;
import com.afperdomo.bodegatech.module.inventorymovement.entity.MovementType;
import com.afperdomo.bodegatech.module.product.entity.ImageStatus;
import com.afperdomo.bodegatech.module.product.repository.ProductImageRepository;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.jpa.domain.Specification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * Tests unitarios de {@link BusinessMetrics}: contador por tipo, gauges desde los repositorios
 * y conservación del último valor cuando la BD falla.
 */
@ExtendWith(MockitoExtension.class)
class BusinessMetricsTest {

    @Mock
    private InventoryRepository inventoryRepository;

    @Mock
    private ProductImageRepository productImageRepository;

    private SimpleMeterRegistry registry;
    private BusinessMetrics metrics;

    @BeforeEach
    void setUp() {
        registry = new SimpleMeterRegistry();
        metrics = new BusinessMetrics(registry, inventoryRepository, productImageRepository);
    }

    @Test
    void registersMovementCountersAtZero() {
        for (MovementType type : MovementType.values()) {
            assertThat(counter(type.name())).isZero();
        }
    }

    @Test
    void movementCreatedIncrementsCounterPerType() {
        metrics.movementCreated(MovementType.SALE_EXIT);
        metrics.movementCreated(MovementType.SALE_EXIT);
        metrics.movementCreated(MovementType.PURCHASE_ENTRY);

        assertThat(counter("SALE_EXIT")).isEqualTo(2.0);
        assertThat(counter("PURCHASE_ENTRY")).isEqualTo(1.0);
    }

    @Test
    void refreshGaugesUsesRepositoryCounts() {
        when(inventoryRepository.count(any(Specification.class))).thenReturn(3L);
        when(productImageRepository.countByStatus(ImageStatus.PROCESSING)).thenReturn(2L);

        metrics.refreshGauges();

        assertThat(gauge(BusinessMetrics.LOW_STOCK)).isEqualTo(3.0);
        assertThat(gauge(BusinessMetrics.PROCESSING_IMAGES)).isEqualTo(2.0);
    }

    @Test
    void refreshGaugesKeepsLastValueWhenDatabaseFails() {
        when(inventoryRepository.count(any(Specification.class))).thenReturn(3L);
        when(productImageRepository.countByStatus(ImageStatus.PROCESSING)).thenReturn(2L);
        metrics.refreshGauges();

        when(inventoryRepository.count(any(Specification.class)))
                .thenThrow(new RuntimeException("database down"));
        metrics.refreshGauges();

        assertThat(gauge(BusinessMetrics.LOW_STOCK)).isEqualTo(3.0);
        assertThat(gauge(BusinessMetrics.PROCESSING_IMAGES)).isEqualTo(2.0);
    }

    private double counter(String type) {
        return registry.get(BusinessMetrics.MOVEMENTS).tag("type", type).counter().count();
    }

    private double gauge(String name) {
        return registry.get(name).gauge().value();
    }
}

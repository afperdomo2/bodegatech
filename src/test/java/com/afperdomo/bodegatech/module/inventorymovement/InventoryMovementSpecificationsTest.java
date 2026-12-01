package com.afperdomo.bodegatech.module.inventorymovement;

import com.afperdomo.bodegatech.module.inventorymovement.entity.InventoryMovement;
import com.afperdomo.bodegatech.module.inventorymovement.entity.MovementType;
import com.afperdomo.bodegatech.module.inventorymovement.repository.InventoryMovementRepository;
import com.afperdomo.bodegatech.module.inventorymovement.repository.InventoryMovementSpecifications;
import com.afperdomo.bodegatech.module.supplier.entity.Supplier;
import com.afperdomo.bodegatech.module.supplier.repository.SupplierRepository;
import com.afperdomo.bodegatech.module.warehouse.entity.Warehouse;
import com.afperdomo.bodegatech.module.warehouse.repository.WarehouseRepository;
import com.afperdomo.bodegatech.support.AbstractPostgresIntegrationSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests de integración de {@link InventoryMovementSpecifications} contra PostgreSQL real.
 */
class InventoryMovementSpecificationsTest extends AbstractPostgresIntegrationSupport {

    @Autowired
    private InventoryMovementRepository movementRepository;

    @Autowired
    private WarehouseRepository warehouseRepository;

    @Autowired
    private SupplierRepository supplierRepository;

    private final Pageable pageable = PageRequest.of(0, 10);

    private Warehouse warehouse;
    private Supplier supplier;

    @BeforeEach
    void setUp() {
        String token = shortId();
        warehouse = warehouseRepository.save(Warehouse.builder()
                .name("Bodega Central " + token)
                .code("BC-" + token)
                .description("Bodega de prueba")
                .isActive(true)
                .build());
        supplier = supplierRepository.save(Supplier.builder()
                .name("Distribuidora " + token)
                .nit("NIT-" + token)
                .contactName("Contacto")
                .email("contacto@proveedor.com")
                .phone("3001234567")
                .address("Calle 1")
                .isActive(true)
                .build());
    }

    @Test
    void matchesReferenceDocumentIgnoringCase() {
        InventoryMovement target = movementRepository.save(movement("FAC-" + shortId(), "Entrada", supplier));
        InventoryMovement other = movementRepository.save(movement("OTR-" + shortId(), "Salida", supplier));

        List<InventoryMovement> result = search("fac-" + target.getReferenceDocument().substring(4));

        assertThat(result)
                .extracting(InventoryMovement::getId)
                .contains(target.getId())
                .doesNotContain(other.getId());
    }

    @Test
    void matchesObservations() {
        InventoryMovement target = movementRepository.save(
                movement("REF-" + shortId(), "Ajuste por inventario físico", supplier));
        InventoryMovement other = movementRepository.save(
                movement("REF-" + shortId(), "Entrada normal", supplier));

        List<InventoryMovement> result = search("inventario FÍSICO");

        assertThat(result)
                .extracting(InventoryMovement::getId)
                .contains(target.getId())
                .doesNotContain(other.getId());
    }

    @Test
    void matchesWarehouseNameAndCode() {
        InventoryMovement target = movementRepository.save(movement("REF-" + shortId(), "Entrada", supplier));

        assertThat(search(warehouse.getName().toLowerCase()))
                .extracting(InventoryMovement::getId)
                .contains(target.getId());
        assertThat(search(warehouse.getCode().toLowerCase()))
                .extracting(InventoryMovement::getId)
                .contains(target.getId());
    }

    @Test
    void matchesSupplierNameAndKeepsMovementsWithoutSupplier() {
        InventoryMovement withSupplier = movementRepository.save(movement("REF-" + shortId(), "Entrada", supplier));
        InventoryMovement withoutSupplier = movementRepository.save(movement("REF-" + shortId(), "Ajuste", null));

        assertThat(search(supplier.getName().toLowerCase()))
                .extracting(InventoryMovement::getId)
                .contains(withSupplier.getId())
                .doesNotContain(withoutSupplier.getId());
        assertThat(search(withoutSupplier.getReferenceDocument().toLowerCase()))
                .extracting(InventoryMovement::getId)
                .contains(withoutSupplier.getId());
    }

    @Test
    void blankSearchReturnsEveryMovement() {
        InventoryMovement first = movementRepository.save(movement("REF-" + shortId(), "Entrada", supplier));
        InventoryMovement second = movementRepository.save(movement("REF-" + shortId(), "Salida", null));

        assertThat(search("   "))
                .extracting(InventoryMovement::getId)
                .contains(first.getId(), second.getId());
    }

    private List<InventoryMovement> search(String term) {
        return movementRepository
                .findAll(InventoryMovementSpecifications.matchesSearch(term), pageable)
                .getContent();
    }

    private InventoryMovement movement(String reference, String observations, Supplier movementSupplier) {
        return InventoryMovement.builder()
                .type(MovementType.PURCHASE_ENTRY)
                .warehouse(warehouse)
                .supplier(movementSupplier)
                .referenceDocument(reference)
                .observations(observations)
                .build();
    }

    private String shortId() {
        return UUID.randomUUID().toString().substring(0, 8);
    }
}

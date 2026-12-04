package com.afperdomo.bodegatech.module.inventorymovement.service;

import com.afperdomo.bodegatech.module.inventory.entity.Inventory;
import com.afperdomo.bodegatech.module.inventory.repository.InventoryRepository;
import com.afperdomo.bodegatech.module.inventorymovement.dto.request.AddMovementDetailsRequest;
import com.afperdomo.bodegatech.module.inventorymovement.dto.request.CreateMovementRequest;
import com.afperdomo.bodegatech.module.inventorymovement.dto.response.InventoryMovementDto;
import com.afperdomo.bodegatech.module.inventorymovement.dto.response.InventoryMovementSummaryDto;
import com.afperdomo.bodegatech.module.inventorymovement.entity.InventoryMovement;
import com.afperdomo.bodegatech.module.inventorymovement.entity.MovementDetail;
import com.afperdomo.bodegatech.module.inventorymovement.entity.MovementType;
import com.afperdomo.bodegatech.module.inventorymovement.mapper.InventoryMovementMapper;
import com.afperdomo.bodegatech.module.inventorymovement.repository.InventoryMovementRepository;
import com.afperdomo.bodegatech.module.inventorymovement.repository.InventoryMovementSpecifications;
import com.afperdomo.bodegatech.module.product.entity.Product;
import com.afperdomo.bodegatech.module.product.repository.ProductRepository;
import com.afperdomo.bodegatech.module.supplier.entity.Supplier;
import com.afperdomo.bodegatech.module.supplier.repository.SupplierRepository;
import com.afperdomo.bodegatech.module.warehouse.entity.Warehouse;
import com.afperdomo.bodegatech.module.warehouse.repository.WarehouseRepository;
import com.afperdomo.bodegatech.common.exception.BusinessException;
import com.afperdomo.bodegatech.common.exception.ResourceNotFoundException;
import com.afperdomo.bodegatech.common.observability.BusinessMetrics;
import com.afperdomo.bodegatech.common.security.CurrentUserAuthorities;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class InventoryMovementService {

    private final InventoryMovementRepository movementRepository;
    private final InventoryRepository inventoryRepository;
    private final WarehouseRepository warehouseRepository;
    private final ProductRepository productRepository;
    private final SupplierRepository supplierRepository;
    private final InventoryMovementMapper mapper;
    private final CurrentUserAuthorities currentUserAuthorities;
    private final BusinessMetrics businessMetrics;

    @Transactional(readOnly = true)
    public Page<InventoryMovementSummaryDto> findAll(Pageable pageable, String search) {
        log.info("Obteniendo movimientos. Página: {}, Tamaño: {}, búsqueda: {}",
                pageable.getPageNumber(), pageable.getPageSize(), search);
        return movementRepository
                .findAll(InventoryMovementSpecifications.matchesSearch(search), pageable)
                .map(mapper::toSummaryDto);
    }

    @Transactional(readOnly = true)
    public InventoryMovementDto findById(UUID id) {
        InventoryMovement movement = movementRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Movimiento de inventario", id));
        return toDto(movement);
    }

    public InventoryMovementDto createMovement(CreateMovementRequest request) {
        log.info("Creando movimiento de inventario. type={}, warehouseId={}, detailCount={}",
                request.getType(), request.getWarehouseId(),
                request.getDetails() != null ? request.getDetails().size() : 0);

        MovementType type = request.getType();
        assertCanRegister(type);

        Warehouse warehouse = warehouseRepository.findById(request.getWarehouseId())
                .orElseThrow(() -> new ResourceNotFoundException("Bodega", request.getWarehouseId()));

        Supplier supplier = null;
        if (request.getSupplierId() != null) {
            supplier = supplierRepository.findById(request.getSupplierId())
                    .orElseThrow(() -> new ResourceNotFoundException("Proveedor", request.getSupplierId()));
        }

        InventoryMovement movement = InventoryMovement.builder()
                .type(type)
                .warehouse(warehouse)
                .supplier(supplier)
                .referenceDocument(request.getReferenceDocument())
                .observations(request.getObservations())
                .build();

        List<DetailInput> details = request.getDetails().stream()
                .map(detail -> new DetailInput(detail.getProductId(), detail.getQuantity()))
                .toList();
        applyDetails(movement, details, type, warehouse);

        InventoryMovement saved = movementRepository.save(movement);
        businessMetrics.movementCreated(type);
        log.info("Movimiento creado exitosamente. id={}, detailCount={}", saved.getId(), saved.getDetails().size());

        return toDto(saved);
    }

    public InventoryMovementDto addDetails(UUID movementId, AddMovementDetailsRequest request) {
        log.info("Agregando detalles al movimiento {}. detailCount={}", movementId, request.getDetails().size());

        InventoryMovement movement = movementRepository.findById(movementId)
                .orElseThrow(() -> new ResourceNotFoundException("Movimiento de inventario", movementId));

        MovementType type = movement.getType();
        Warehouse warehouse = movement.getWarehouse();

        List<DetailInput> details = request.getDetails().stream()
                .map(item -> new DetailInput(item.getProductId(), item.getQuantity()))
                .toList();
        applyDetails(movement, details, type, warehouse);

        InventoryMovement saved = movementRepository.save(movement);
        log.info("Detalles agregados al movimiento {}. Total detalles={}", movementId, saved.getDetails().size());

        return toDto(saved);
    }

    /**
     * Aplica las líneas del movimiento actualizando el stock de cada producto.
     *
     * <p>Carga todos los productos y todos los inventarios de la bodega en dos
     * consultas (no una por línea) y persiste el stock una sola vez al final.
     * Las líneas repetidas del mismo producto se acumulan en orden.
     *
     * @param movement movimiento al que se añaden los detalles
     * @param details  líneas con producto y cantidad
     * @param type     tipo de movimiento, define si suma o resta stock
     * @param warehouse bodega sobre la que se aplica el movimiento
     * @throws ResourceNotFoundException si algún producto no existe
     * @throws BusinessException si una salida supera el stock disponible
     */
    private void applyDetails(InventoryMovement movement, List<DetailInput> details,
                              MovementType type, Warehouse warehouse) {
        if (details.isEmpty()) {
            return;
        }

        Map<UUID, Product> products = loadProducts(details);
        Map<UUID, Inventory> inventories = loadInventories(details, warehouse);

        boolean isEntry = isEntryType(type);
        LocalDateTime now = LocalDateTime.now();

        for (DetailInput detail : details) {
            Product product = products.get(detail.productId());
            Inventory inventory = inventories.computeIfAbsent(detail.productId(),
                    productId -> Inventory.builder()
                            .product(product)
                            .warehouse(warehouse)
                            .quantity(BigDecimal.ZERO)
                            .reservedQuantity(BigDecimal.ZERO)
                            .build());

            BigDecimal previousStock = inventory.getQuantity();
            BigDecimal available = previousStock.subtract(inventory.getReservedQuantity());

            if (!isEntry && available.compareTo(detail.quantity()) < 0) {
                throw new BusinessException(
                        "INSUFFICIENT_STOCK",
                        String.format("Stock insuficiente para el producto '%s' en bodega '%s'. Disponible: %s, solicitado: %s",
                                product.getName(), warehouse.getName(), available, detail.quantity())
                );
            }

            BigDecimal currentStock = isEntry
                    ? previousStock.add(detail.quantity())
                    : previousStock.subtract(detail.quantity());

            inventory.setQuantity(currentStock);
            inventory.setLastMovementAt(now);

            movement.addDetail(MovementDetail.builder()
                    .product(product)
                    .quantity(detail.quantity())
                    .previousStock(previousStock)
                    .currentStock(currentStock)
                    .build());
        }

        inventoryRepository.saveAll(inventories.values());
    }

    /**
     * Carga de una sola consulta los productos referenciados por las líneas.
     *
     * @throws ResourceNotFoundException si alguno de los IDs no existe
     */
    private Map<UUID, Product> loadProducts(List<DetailInput> details) {
        List<UUID> productIds = details.stream().map(DetailInput::productId).distinct().toList();

        Map<UUID, Product> products = productRepository.findAllById(productIds).stream()
                .collect(Collectors.toMap(Product::getId, Function.identity()));

        for (UUID productId : productIds) {
            if (!products.containsKey(productId)) {
                throw new ResourceNotFoundException("Producto", productId);
            }
        }
        return products;
    }

    /**
     * Carga de una sola consulta los inventarios de la bodega para los productos dados.
     */
    private Map<UUID, Inventory> loadInventories(List<DetailInput> details, Warehouse warehouse) {
        List<UUID> productIds = details.stream().map(DetailInput::productId).distinct().toList();

        return inventoryRepository.findByWarehouseIdAndProductIdIn(warehouse.getId(), productIds).stream()
                .collect(Collectors.toMap(inventory -> inventory.getProduct().getId(), Function.identity()));
    }

    /**
     * Restringe los ajustes de stock a ADMIN y SUPERVISOR.
     *
     * <p>El rol OPERADOR solo puede registrar entradas, salidas y traslados.
     *
     * @param type tipo de movimiento solicitado
     * @throws AccessDeniedException si el usuario no puede registrar ese tipo
     */
    private void assertCanRegister(MovementType type) {
        boolean isAdjustment = type == MovementType.ADJUSTMENT_POS || type == MovementType.ADJUSTMENT_NEG;
        if (isAdjustment && !currentUserAuthorities.hasAnyRole("ADMIN", "SUPERVISOR")) {
            throw new AccessDeniedException("Solo ADMIN o SUPERVISOR pueden registrar ajustes de stock");
        }
    }

    private boolean isEntryType(MovementType type) {
        return type.isStockIncrease();
    }

    private InventoryMovementDto toDto(InventoryMovement movement) {
        return InventoryMovementDto.builder()
                .id(movement.getId())
                .type(movement.getType().name())
                .createdAt(movement.getCreatedAt())
                .updatedAt(movement.getUpdatedAt())
                .version(movement.getVersion())
                .warehouse(InventoryMovementMapper.warehouseInfo(movement.getWarehouse()))
                .supplier(InventoryMovementMapper.supplierInfo(movement.getSupplier()))
                .referenceDocument(movement.getReferenceDocument())
                .observations(movement.getObservations())
                .detailCount(movement.getDetails() != null ? movement.getDetails().size() : 0)
                .details(movement.getDetails() != null
                        ? movement.getDetails().stream().map(m -> mapper.toDetailDto(m)).toList()
                        : List.of())
                .build();
    }

    /**
     * Línea de detalle desacoplada del DTO de request.
     */
    private record DetailInput(UUID productId, BigDecimal quantity) {
    }
}

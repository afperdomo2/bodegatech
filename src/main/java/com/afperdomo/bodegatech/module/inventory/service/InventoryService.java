package com.afperdomo.bodegatech.module.inventory.service;

import com.afperdomo.bodegatech.module.inventory.dto.response.InventoryDto;
import com.afperdomo.bodegatech.module.inventory.dto.response.InventorySummaryDto;
import com.afperdomo.bodegatech.module.inventory.dto.response.InventoryStatsDto;
import com.afperdomo.bodegatech.module.inventory.entity.Inventory;
import com.afperdomo.bodegatech.module.inventory.mapper.InventoryMapper;
import com.afperdomo.bodegatech.module.inventory.repository.InventoryRepository;
import com.afperdomo.bodegatech.module.inventory.repository.InventorySpecifications;
import com.afperdomo.bodegatech.common.exception.ResourceNotFoundException;
import com.afperdomo.bodegatech.common.security.CurrentUserAuthorities;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class InventoryService {

    private final InventoryRepository inventoryRepository;
    private final InventoryMapper inventoryMapper;
    private final CurrentUserAuthorities currentUserAuthorities;

    @Transactional(readOnly = true)
    public Page<InventorySummaryDto> findAll(Pageable pageable, UUID warehouseId, UUID productId, Boolean lowStock, String search) {
        log.info("Obteniendo inventario. warehouseId={}, productId={}, lowStock={}, búsqueda={}, page={}, size={}",
                warehouseId, productId, lowStock, search, pageable.getPageNumber(), pageable.getPageSize());

        Specification<Inventory> spec = Specification.allOf(
                InventorySpecifications.hasWarehouseId(warehouseId),
                InventorySpecifications.hasProductId(productId),
                InventorySpecifications.matchesSearch(search)
        );

        if (lowStock != null && lowStock) {
            spec = spec.and(InventorySpecifications.hasLowStock());
        }

        return inventoryRepository.findAll(spec, pageable)
                .map(inventoryMapper::toSummaryDto);
    }

    @Transactional(readOnly = true)
    public InventoryStatsDto getStats(UUID warehouseId) {
        Specification<Inventory> base = InventorySpecifications.hasWarehouseId(warehouseId);
        return InventoryStatsDto.builder()
                .total(inventoryRepository.count(base))
                .lowStock(inventoryRepository.count(base.and(InventorySpecifications.hasLowStock())))
                .build();
    }

    @Transactional(readOnly = true)
    public InventoryDto findById(UUID id) {
        log.info("Obteniendo inventario con ID: {}", id);

        Inventory inventory = inventoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Inventario", id));

        return toInventoryDto(inventory);
    }

    private InventoryDto toInventoryDto(Inventory inventory) {
        BigDecimal available = inventory.getQuantity().subtract(inventory.getReservedQuantity());

        InventoryDto dto = InventoryDto.builder()
                .id(inventory.getId())
                .createdAt(inventory.getCreatedAt())
                .updatedAt(inventory.getUpdatedAt())
                .version(inventory.getVersion())
                .product(inventoryMapper.productInfo(inventory.getProduct()))
                .warehouse(InventoryMapper.warehouseInfo(inventory.getWarehouse()))
                .quantity(inventory.getQuantity())
                .reservedQuantity(inventory.getReservedQuantity())
                .availableQuantity(available)
                .lastMovementAt(inventory.getLastMovementAt())
                .build();

        if (!currentUserAuthorities.hasAnyRole("ADMIN", "SUPERVISOR", "CONSULTOR")) {
            dto.getProduct().setCostPrice(null);
        }
        return dto;
    }
}
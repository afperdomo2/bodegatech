package com.afperdomo.bodegatech.module.inventory;

import com.afperdomo.bodegatech.common.exception.ResourceNotFoundException;
import com.afperdomo.bodegatech.common.security.CurrentUserAuthorities;
import com.afperdomo.bodegatech.module.inventory.dto.response.InventoryStatsDto;
import com.afperdomo.bodegatech.module.inventory.dto.response.InventoryDto;
import com.afperdomo.bodegatech.module.inventory.dto.response.InventorySummaryDto;
import com.afperdomo.bodegatech.module.inventory.entity.Inventory;
import com.afperdomo.bodegatech.module.inventory.mapper.InventoryMapper;
import com.afperdomo.bodegatech.module.inventory.repository.InventoryRepository;
import com.afperdomo.bodegatech.module.inventory.service.InventoryService;
import com.afperdomo.bodegatech.module.product.entity.Product;
import com.afperdomo.bodegatech.module.user.enums.UserRole;
import com.afperdomo.bodegatech.module.warehouse.entity.Warehouse;
import com.afperdomo.bodegatech.support.SecurityTestSupport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Tests unitarios de {@link InventoryService}.
 */
@ExtendWith(MockitoExtension.class)
class InventoryServiceTest {

    @Mock
    private InventoryRepository inventoryRepository;

    @Mock
    private InventoryMapper inventoryMapper;

    @Spy
    private CurrentUserAuthorities currentUserAuthorities = new CurrentUserAuthorities();

    @InjectMocks
    private InventoryService inventoryService;

    private UUID inventoryId;
    private Product product;
    private Warehouse warehouse;
    private Inventory inventory;
    private InventorySummaryDto summaryDto;

    @BeforeEach
    void setUp() {
        SecurityTestSupport.authenticate(UserRole.ADMIN);
        inventoryId = UUID.randomUUID();

        product = Product.builder().name("Laptop Dell").sku("LAP-XXX-0001").build();
        product.setId(UUID.randomUUID());

        warehouse = Warehouse.builder().name("Bodega Principal").code("BDG-001").build();
        warehouse.setId(UUID.randomUUID());

        inventory = Inventory.builder()
                .product(product)
                .warehouse(warehouse)
                .quantity(new BigDecimal("10.0000"))
                .reservedQuantity(new BigDecimal("3.0000"))
                .build();
        inventory.setId(inventoryId);

        summaryDto = InventorySummaryDto.builder().id(inventoryId).build();
    }

    @Test
    void findAllWithoutFiltersReturnsPage() {
        Pageable pageable = PageRequest.of(0, 10);
        Page<Inventory> page = new PageImpl<>(List.of(inventory), pageable, 1);
        when(inventoryRepository.findAll(any(Specification.class), eq(pageable))).thenReturn(page);
        when(inventoryMapper.toSummaryDto(inventory)).thenReturn(summaryDto);

        Page<InventorySummaryDto> result = inventoryService.findAll(pageable, null, null, null, null);

        assertThat(result.getContent()).containsExactly(summaryDto);
    }

    @Test
    void findAllWithLowStockFilterAddsSpecification() {
        Pageable pageable = PageRequest.of(0, 10);
        Page<Inventory> page = new PageImpl<>(List.of(inventory), pageable, 1);
        when(inventoryRepository.findAll(any(Specification.class), eq(pageable))).thenReturn(page);
        when(inventoryMapper.toSummaryDto(inventory)).thenReturn(summaryDto);

        Page<InventorySummaryDto> result = inventoryService.findAll(pageable, null, null, true, null);

        assertThat(result.getContent()).containsExactly(summaryDto);
        verify(inventoryRepository).findAll(any(Specification.class), eq(pageable));
    }

    @Test
    void findAllWithFalseLowStockDoesNotFilterLowStock() {
        Pageable pageable = PageRequest.of(0, 10);
        Page<Inventory> page = new PageImpl<>(List.of(inventory), pageable, 1);
        when(inventoryRepository.findAll(any(Specification.class), eq(pageable))).thenReturn(page);
        when(inventoryMapper.toSummaryDto(inventory)).thenReturn(summaryDto);

        inventoryService.findAll(pageable, UUID.randomUUID(), UUID.randomUUID(), false, null);

        verify(inventoryRepository).findAll(any(Specification.class), eq(pageable));
    }

    @Test
    void findByIdReturnsAvailableQuantity() {
        InventoryDto.ProductInfo productInfo = InventoryDto.ProductInfo.builder()
                .id(product.getId())
                .name(product.getName())
                .build();

        when(inventoryRepository.findById(inventoryId)).thenReturn(Optional.of(inventory));
        when(inventoryMapper.productInfo(product)).thenReturn(productInfo);

        InventoryDto result = inventoryService.findById(inventoryId);

        assertThat(result.getQuantity()).isEqualByComparingTo("10.0000");
        assertThat(result.getReservedQuantity()).isEqualByComparingTo("3.0000");
        assertThat(result.getAvailableQuantity()).isEqualByComparingTo("7.0000");
        assertThat(result.getProduct()).isSameAs(productInfo);
        assertThat(result.getWarehouse().getCode()).isEqualTo("BDG-001");
    }

    @AfterEach
    void tearDown() {
        SecurityTestSupport.clear();
    }

    @Test
    void findByIdHidesCostForOperador() {
        InventoryDto.ProductInfo productInfo = InventoryDto.ProductInfo.builder()
                .id(product.getId())
                .name(product.getName())
                .costPrice(new BigDecimal("12.5000"))
                .build();

        when(inventoryRepository.findById(inventoryId)).thenReturn(Optional.of(inventory));
        when(inventoryMapper.productInfo(product)).thenReturn(productInfo);

        SecurityTestSupport.authenticate(UserRole.OPERADOR);
        InventoryDto result = inventoryService.findById(inventoryId);

        assertThat(result.getProduct().getCostPrice()).isNull();
    }

    @Test
    void findByIdWithMissingIdThrows() {
        when(inventoryRepository.findById(inventoryId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> inventoryService.findById(inventoryId))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void findAllKeepsEmptyPage() {
        Pageable pageable = PageRequest.of(0, 10);
        when(inventoryRepository.findAll(any(Specification.class), eq(pageable)))
                .thenReturn(Page.empty(pageable));

        assertThat(inventoryService.findAll(pageable, null, null, true, null)).isEmpty();
    }

    @Test
    void getStatsCountsTotalAndLowStock() {
        when(inventoryRepository.count(any(Specification.class))).thenReturn(120L, 8L);

        InventoryStatsDto stats = inventoryService.getStats(null);

        assertThat(stats.getTotal()).isEqualTo(120L);
        assertThat(stats.getLowStock()).isEqualTo(8L);
    }
}

package com.afperdomo.bodegatech.module.inventorymovement;

import com.afperdomo.bodegatech.common.exception.BusinessException;
import com.afperdomo.bodegatech.common.exception.ResourceNotFoundException;
import com.afperdomo.bodegatech.common.observability.BusinessMetrics;
import com.afperdomo.bodegatech.common.security.CurrentUserAuthorities;
import com.afperdomo.bodegatech.module.inventory.entity.Inventory;
import com.afperdomo.bodegatech.module.inventory.repository.InventoryRepository;
import com.afperdomo.bodegatech.module.inventorymovement.dto.request.AddMovementDetailsRequest;
import com.afperdomo.bodegatech.module.inventorymovement.dto.request.CreateMovementRequest;
import com.afperdomo.bodegatech.module.inventorymovement.dto.response.InventoryMovementDto;
import com.afperdomo.bodegatech.module.inventorymovement.dto.response.InventoryMovementSummaryDto;
import com.afperdomo.bodegatech.module.inventorymovement.dto.response.MovementDetailDto;
import com.afperdomo.bodegatech.module.inventorymovement.entity.InventoryMovement;
import com.afperdomo.bodegatech.module.inventorymovement.entity.MovementDetail;
import com.afperdomo.bodegatech.module.inventorymovement.entity.MovementType;
import com.afperdomo.bodegatech.module.inventorymovement.mapper.InventoryMovementMapper;
import com.afperdomo.bodegatech.module.inventorymovement.repository.InventoryMovementRepository;
import com.afperdomo.bodegatech.module.inventorymovement.service.InventoryMovementService;
import com.afperdomo.bodegatech.module.product.entity.Product;
import com.afperdomo.bodegatech.module.product.repository.ProductRepository;
import com.afperdomo.bodegatech.module.supplier.entity.Supplier;
import com.afperdomo.bodegatech.module.supplier.repository.SupplierRepository;
import com.afperdomo.bodegatech.module.user.enums.UserRole;
import com.afperdomo.bodegatech.module.warehouse.entity.Warehouse;
import com.afperdomo.bodegatech.module.warehouse.repository.WarehouseRepository;
import com.afperdomo.bodegatech.support.SecurityTestSupport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Tests unitarios de {@link InventoryMovementService}.
 * Cubre el cálculo de stock por tipo de movimiento y la validación de disponibilidad.
 */
@ExtendWith(MockitoExtension.class)
class InventoryMovementServiceTest {

    @Mock
    private InventoryMovementRepository movementRepository;

    @Mock
    private InventoryRepository inventoryRepository;

    @Mock
    private WarehouseRepository warehouseRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private SupplierRepository supplierRepository;

    @Mock
    private InventoryMovementMapper mapper;

    @Mock
    private BusinessMetrics businessMetrics;

    private InventoryMovementService service;

    private final CurrentUserAuthorities currentUserAuthorities = new CurrentUserAuthorities();

    private UUID warehouseId;
    private UUID supplierId;
    private UUID productId;

    private Warehouse warehouse;
    private Supplier supplier;
    private Product product;
    private Inventory inventory;

    @BeforeEach
    void setUp() {
        SecurityTestSupport.authenticate(UserRole.ADMIN);
        service = new InventoryMovementService(
                movementRepository, inventoryRepository, warehouseRepository,
                productRepository, supplierRepository, mapper, currentUserAuthorities, businessMetrics);

        warehouseId = UUID.randomUUID();
        supplierId = UUID.randomUUID();
        productId = UUID.randomUUID();

        warehouse = Warehouse.builder().name("Bodega Principal").code("BDG-001").build();
        warehouse.setId(warehouseId);

        supplier = Supplier.builder().name("Proveedor ABC").nit("123").build();
        supplier.setId(supplierId);

        product = Product.builder().name("Laptop Dell").sku("LAP-XXX-0001").build();
        product.setId(productId);

        inventory = Inventory.builder()
                .product(product)
                .warehouse(warehouse)
                .quantity(new BigDecimal("10.0000"))
                .reservedQuantity(BigDecimal.ZERO)
                .build();
        inventory.setId(UUID.randomUUID());
    }

    // -------------------------------------------------------------------------
    // Consultas
    // -------------------------------------------------------------------------

    @Test
    void findAllMapsPageToSummary() {
        Pageable pageable = PageRequest.of(0, 10);
        InventoryMovement movement = movement(MovementType.PURCHASE_ENTRY);
        Page<InventoryMovement> page = new PageImpl<>(List.of(movement), pageable, 1);
        InventoryMovementSummaryDto dto = InventoryMovementSummaryDto.builder()
                .id(UUID.randomUUID())
                .type("PURCHASE_ENTRY")
                .build();

        when(movementRepository.findAll(any(Specification.class), eq(pageable))).thenReturn(page);
        when(mapper.toSummaryDto(movement)).thenReturn(dto);

        Page<InventoryMovementSummaryDto> result = service.findAll(pageable, null);

        assertThat(result.getContent()).containsExactly(dto);
        verify(movementRepository).findAll(any(Specification.class), eq(pageable));
    }

    @Test
    void findAllWithSearchTermUsesSpecification() {
        Pageable pageable = PageRequest.of(0, 10);
        InventoryMovement movement = movement(MovementType.PURCHASE_ENTRY);
        Page<InventoryMovement> page = new PageImpl<>(List.of(movement), pageable, 1);
        InventoryMovementSummaryDto dto = InventoryMovementSummaryDto.builder()
                .id(UUID.randomUUID())
                .type("PURCHASE_ENTRY")
                .build();

        when(movementRepository.findAll(any(Specification.class), eq(pageable))).thenReturn(page);
        when(mapper.toSummaryDto(movement)).thenReturn(dto);

        Page<InventoryMovementSummaryDto> result = service.findAll(pageable, "fac-001");

        assertThat(result.getContent()).containsExactly(dto);
        verify(movementRepository).findAll(any(Specification.class), eq(pageable));
    }

    @Test
    void findByIdReturnsMovementDetail() {
        UUID movementId = UUID.randomUUID();
        InventoryMovement movement = movement(MovementType.PURCHASE_ENTRY);
        movement.setSupplier(supplier);
        movement.setReferenceDocument("FAC-001");
        movement.setObservations("Entrada");
        movement.setId(movementId);

        when(movementRepository.findById(movementId)).thenReturn(Optional.of(movement));

        InventoryMovementDto result = service.findById(movementId);

        assertThat(result.getId()).isEqualTo(movementId);
        assertThat(result.getType()).isEqualTo("PURCHASE_ENTRY");
        assertThat(result.getWarehouse().getName()).isEqualTo("Bodega Principal");
        assertThat(result.getWarehouse().getCode()).isEqualTo("BDG-001");
        assertThat(result.getSupplier().getName()).isEqualTo("Proveedor ABC");
        assertThat(result.getReferenceDocument()).isEqualTo("FAC-001");
        assertThat(result.getDetailCount()).isZero();
        assertThat(result.getDetails()).isEmpty();
    }

    @Test
    void findByIdWithMissingMovementThrows() {
        UUID movementId = UUID.randomUUID();
        when(movementRepository.findById(movementId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.findById(movementId))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @AfterEach
    void tearDown() {
        SecurityTestSupport.clear();
    }

    @Test
    void operadorCannotCreateAdjustment() {
        SecurityTestSupport.authenticate(UserRole.OPERADOR);

        assertThatThrownBy(() -> service.createMovement(
                request(MovementType.ADJUSTMENT_POS, BigDecimal.ONE)))
                .isInstanceOf(AccessDeniedException.class);
    }

    // -------------------------------------------------------------------------
    // createMovement
    // -------------------------------------------------------------------------

    @Test
    void createPurchaseEntryIncreasesStockAndRegistersDetail() {
        stubPurchaseScenario(inventory);

        InventoryMovementDto result = service.createMovement(request(MovementType.PURCHASE_ENTRY, new BigDecimal("5.0000")));

        assertThat(inventory.getQuantity()).isEqualByComparingTo("15.0000");
        assertThat(inventory.getLastMovementAt()).isNotNull();
        assertThat(result.getDetailCount()).isEqualTo(1);
        assertThat(movementDetails()).hasSize(1);
        assertThat(movementDetails().getFirst().getPreviousStock()).isEqualByComparingTo("10.0000");
        assertThat(movementDetails().getFirst().getCurrentStock()).isEqualByComparingTo("15.0000");
        verify(businessMetrics).movementCreated(MovementType.PURCHASE_ENTRY);
    }

    @Test
    void createSaleExitDecreasesStockAndRegistersDetail() {
        stubSaleScenario(inventory);

        InventoryMovementDto result = service.createMovement(request(MovementType.SALE_EXIT, new BigDecimal("4.0000")));

        assertThat(inventory.getQuantity()).isEqualByComparingTo("6.0000");
        assertThat(result.getDetailCount()).isEqualTo(1);
        assertThat(movementDetails().getFirst().getCurrentStock()).isEqualByComparingTo("6.0000");
    }

    @Test
    void createMovementWithMissingWarehouseThrows() {
        when(warehouseRepository.findById(warehouseId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.createMovement(request(MovementType.PURCHASE_ENTRY, BigDecimal.ONE)))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(movementRepository, never()).save(any());
    }

    @Test
    void createMovementWithMissingSupplierThrows() {
        CreateMovementRequest request = CreateMovementRequest.builder()
                .type(MovementType.PURCHASE_ENTRY)
                .warehouseId(warehouseId)
                .supplierId(supplierId)
                .details(List.of(detailRequest(new BigDecimal("1.0000"))))
                .build();

        when(warehouseRepository.findById(warehouseId)).thenReturn(Optional.of(warehouse));
        when(supplierRepository.findById(supplierId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.createMovement(request))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(movementRepository, never()).save(any());
    }

    @Test
    void createMovementWithMissingProductThrows() {
        when(warehouseRepository.findById(warehouseId)).thenReturn(Optional.of(warehouse));
        when(productRepository.findAllById(List.of(productId))).thenReturn(List.of());

        assertThatThrownBy(() -> service.createMovement(request(MovementType.PURCHASE_ENTRY, BigDecimal.ONE)))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(movementRepository, never()).save(any());
    }

    @Test
    void createMovementWithoutSupplierLeavesSupplierNull() {
        stubPurchaseScenario(inventory);

        InventoryMovementDto result = service.createMovement(request(MovementType.PURCHASE_ENTRY, BigDecimal.ONE));

        assertThat(result.getSupplier()).isNull();
        verify(supplierRepository, never()).findById(any());
    }

    @Test
    void createMovementCreatesInventoryWhenProductIsNotInWarehouse() {
        when(warehouseRepository.findById(warehouseId)).thenReturn(Optional.of(warehouse));
        when(productRepository.findAllById(List.of(productId))).thenReturn(List.of(product));
        when(inventoryRepository.findByWarehouseIdAndProductIdIn(warehouseId, List.of(productId)))
                .thenReturn(List.of());
        stubMovementSave();
        when(mapper.toDetailDto(any(MovementDetail.class))).thenReturn(MovementDetailDto.builder().build());

        service.createMovement(request(MovementType.PURCHASE_ENTRY, new BigDecimal("5.0000")));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Iterable<Inventory>> captor = ArgumentCaptor.forClass(Iterable.class);
        verify(inventoryRepository).saveAll(captor.capture());
        assertThat(captor.getValue()).hasSize(1);
        assertThat(captor.getValue().iterator().next().getQuantity()).isEqualByComparingTo("5.0000");
        assertThat(movementDetails()).hasSize(1);
        assertThat(movementDetails().getFirst().getPreviousStock()).isEqualByComparingTo("0.0000");
        assertThat(movementDetails().getFirst().getCurrentStock()).isEqualByComparingTo("5.0000");
    }

    @Test
    void createMovementWithInsufficientStockThrows() {
        inventory.setQuantity(new BigDecimal("3.0000"));
        inventory.setReservedQuantity(new BigDecimal("1.0000"));
        when(warehouseRepository.findById(warehouseId)).thenReturn(Optional.of(warehouse));
        when(productRepository.findAllById(List.of(productId))).thenReturn(List.of(product));
        when(inventoryRepository.findByWarehouseIdAndProductIdIn(warehouseId, List.of(productId)))
                .thenReturn(List.of(inventory));

        assertThatThrownBy(() -> service.createMovement(request(MovementType.SALE_EXIT, new BigDecimal("5.0000"))))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Stock insuficiente")
                .hasMessageContaining("Laptop Dell")
                .hasMessageContaining("Bodega Principal");

        verify(inventoryRepository, never()).saveAll(any());
        verify(movementRepository, never()).save(any());
    }

    @Test
    void createMovementAllowsUsingExactlyTheAvailableStock() {
        inventory.setQuantity(new BigDecimal("10.0000"));
        inventory.setReservedQuantity(new BigDecimal("8.0000"));
        stubSaleScenario(inventory);

        service.createMovement(request(MovementType.SALE_EXIT, new BigDecimal("2.0000")));

        assertThat(inventory.getQuantity()).isEqualByComparingTo("8.0000");
    }

    // -------------------------------------------------------------------------
    // addDetails
    // -------------------------------------------------------------------------

    @Test
    void addDetailsAppendsToExistingMovement() {
        UUID movementId = UUID.randomUUID();
        InventoryMovement movement = movement(MovementType.PURCHASE_ENTRY);
        movement.setId(movementId);

        when(movementRepository.findById(movementId)).thenReturn(Optional.of(movement));
        when(productRepository.findAllById(List.of(productId))).thenReturn(List.of(product));
        when(inventoryRepository.findByWarehouseIdAndProductIdIn(warehouseId, List.of(productId)))
                .thenReturn(List.of(inventory));
        stubMovementSave();
        when(mapper.toDetailDto(any(MovementDetail.class))).thenReturn(MovementDetailDto.builder().build());

        AddMovementDetailsRequest request = AddMovementDetailsRequest.builder()
                .details(List.of(AddMovementDetailsRequest.MovementDetailItem.builder()
                        .productId(productId)
                        .quantity(new BigDecimal("3.0000"))
                        .build()))
                .build();

        InventoryMovementDto result = service.addDetails(movementId, request);

        assertThat(result.getDetailCount()).isEqualTo(1);
        assertThat(inventory.getQuantity()).isEqualByComparingTo("13.0000");
        verify(movementRepository).save(movement);
    }

    @Test
    void addDetailsWithMissingMovementThrows() {
        UUID movementId = UUID.randomUUID();
        when(movementRepository.findById(movementId)).thenReturn(Optional.empty());

        AddMovementDetailsRequest request = AddMovementDetailsRequest.builder()
                .details(List.of(AddMovementDetailsRequest.MovementDetailItem.builder()
                        .productId(productId)
                        .quantity(BigDecimal.ONE)
                        .build()))
                .build();

        assertThatThrownBy(() -> service.addDetails(movementId, request))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void addDetailsWithInsufficientStockThrows() {
        UUID movementId = UUID.randomUUID();
        InventoryMovement movement = movement(MovementType.SALE_EXIT);
        movement.setId(movementId);
        inventory.setQuantity(new BigDecimal("2.0000"));

        when(movementRepository.findById(movementId)).thenReturn(Optional.of(movement));
        when(productRepository.findAllById(List.of(productId))).thenReturn(List.of(product));
        when(inventoryRepository.findByWarehouseIdAndProductIdIn(warehouseId, List.of(productId)))
                .thenReturn(List.of(inventory));

        AddMovementDetailsRequest request = AddMovementDetailsRequest.builder()
                .details(List.of(AddMovementDetailsRequest.MovementDetailItem.builder()
                        .productId(productId)
                        .quantity(new BigDecimal("5.0000"))
                        .build()))
                .build();

        assertThatThrownBy(() -> service.addDetails(movementId, request))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Stock insuficiente");
    }

    // -------------------------------------------------------------------------
    // Clasificación de tipos (entrada vs salida)
    // -------------------------------------------------------------------------

    @ParameterizedTest
    @EnumSource(value = MovementType.class, names = {"PURCHASE_ENTRY", "TRANSFER_ENTRY", "ADJUSTMENT_POS"})
    void entryTypesIncreaseStock(MovementType type) {
        stubPurchaseScenario(inventory);

        service.createMovement(request(type, new BigDecimal("5.0000")));

        assertThat(inventory.getQuantity()).isEqualByComparingTo("15.0000");
    }

    @ParameterizedTest
    @EnumSource(value = MovementType.class, names = {"SALE_EXIT", "TRANSFER_EXIT", "ADJUSTMENT_NEG"})
    void exitTypesDecreaseStock(MovementType type) {
        stubSaleScenario(inventory);

        service.createMovement(request(type, new BigDecimal("5.0000")));

        assertThat(inventory.getQuantity()).isEqualByComparingTo("5.0000");
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private void stubPurchaseScenario(Inventory currentInventory) {
        when(warehouseRepository.findById(warehouseId)).thenReturn(Optional.of(warehouse));
        when(productRepository.findAllById(List.of(productId))).thenReturn(List.of(product));
        when(inventoryRepository.findByWarehouseIdAndProductIdIn(warehouseId, List.of(productId)))
                .thenReturn(List.of(currentInventory));
        stubMovementSave();
        when(mapper.toDetailDto(any(MovementDetail.class))).thenReturn(MovementDetailDto.builder().build());
    }

    private void stubSaleScenario(Inventory currentInventory) {
        stubPurchaseScenario(currentInventory);
    }

    private void stubMovementSave() {
        when(movementRepository.save(any(InventoryMovement.class))).thenAnswer(invocation -> {
            savedMovement = invocation.getArgument(0);
            return savedMovement;
        });
    }

    private CreateMovementRequest request(MovementType type, BigDecimal quantity) {
        return CreateMovementRequest.builder()
                .type(type)
                .warehouseId(warehouseId)
                .details(List.of(detailRequest(quantity)))
                .build();
    }

    private CreateMovementRequest.MovementDetailRequest detailRequest(BigDecimal quantity) {
        return CreateMovementRequest.MovementDetailRequest.builder()
                .productId(productId)
                .quantity(quantity)
                .build();
    }

    private InventoryMovement movement(MovementType type) {
        return InventoryMovement.builder()
                .type(type)
                .warehouse(warehouse)
                .build();
    }

    private List<MovementDetail> movementDetails() {
        return savedMovement == null ? List.of() : savedMovement.getDetails();
    }

    private InventoryMovement savedMovement;
}

package com.afperdomo.bodegatech.module.supplier;

import com.afperdomo.bodegatech.common.exception.NitAlreadyExistsException;
import com.afperdomo.bodegatech.common.exception.ResourceNotFoundException;
import com.afperdomo.bodegatech.common.response.StatusStatsDto;
import com.afperdomo.bodegatech.module.supplier.dto.request.CreateSupplierRequest;
import com.afperdomo.bodegatech.module.supplier.dto.request.UpdateSupplierRequest;
import com.afperdomo.bodegatech.module.supplier.dto.response.SupplierDto;
import com.afperdomo.bodegatech.module.supplier.entity.Supplier;
import com.afperdomo.bodegatech.module.supplier.mapper.SupplierMapper;
import com.afperdomo.bodegatech.module.supplier.repository.SupplierRepository;
import com.afperdomo.bodegatech.module.supplier.service.SupplierService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Tests unitarios de {@link SupplierService}.
 */
@ExtendWith(MockitoExtension.class)
class SupplierServiceTest {

    @Mock
    private SupplierRepository supplierRepository;

    @Mock
    private SupplierMapper supplierMapper;

    @InjectMocks
    private SupplierService supplierService;

    private UUID supplierId;
    private Supplier supplier;
    private SupplierDto supplierDto;

    @BeforeEach
    void setUp() {
        supplierId = UUID.randomUUID();
        supplier = Supplier.builder()
                .name("Proveedor ABC")
                .nit("123456789")
                .contactName("Ana Pérez")
                .email("ana@proveedor.com")
                .phone("3001234567")
                .address("Calle 1")
                .isActive(true)
                .build();
        supplier.setId(supplierId);

        supplierDto = SupplierDto.builder()
                .id(supplierId)
                .name("Proveedor ABC")
                .nit("123456789")
                .build();
    }

    @Test
    void findAllSuppliersWithoutFilterUsesFindAll() {
        Pageable pageable = PageRequest.of(0, 10);
        Page<Supplier> page = new PageImpl<>(List.of(supplier), pageable, 1);
        when(supplierRepository.findAll(pageable)).thenReturn(page);
        when(supplierMapper.toDto(supplier)).thenReturn(supplierDto);

        Page<SupplierDto> result = supplierService.findAllSuppliers(pageable, null);

        assertThat(result.getContent()).containsExactly(supplierDto);
        verify(supplierRepository).findAll(pageable);
    }

    @Test
    void findAllSuppliersActiveUsesFindAllActive() {
        Pageable pageable = PageRequest.of(0, 10);
        Page<Supplier> page = new PageImpl<>(List.of(supplier), pageable, 1);
        when(supplierRepository.findAllActive(pageable)).thenReturn(page);
        when(supplierMapper.toDto(supplier)).thenReturn(supplierDto);

        supplierService.findAllSuppliers(pageable, true);

        verify(supplierRepository).findAllActive(pageable);
    }

    @Test
    void findAllSuppliersInactiveUsesFindAllInactive() {
        Pageable pageable = PageRequest.of(0, 10);
        Page<Supplier> page = new PageImpl<>(List.of(supplier), pageable, 1);
        when(supplierRepository.findAllInactive(pageable)).thenReturn(page);
        when(supplierMapper.toDto(supplier)).thenReturn(supplierDto);

        supplierService.findAllSuppliers(pageable, false);

        verify(supplierRepository).findAllInactive(pageable);
    }

    @Test
    void findSupplierByIdReturnsDto() {
        when(supplierRepository.findById(supplierId)).thenReturn(Optional.of(supplier));
        when(supplierMapper.toDto(supplier)).thenReturn(supplierDto);

        assertThat(supplierService.findSupplierById(supplierId)).isSameAs(supplierDto);
    }

    @Test
    void findSupplierByIdWithMissingIdThrows() {
        when(supplierRepository.findById(supplierId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> supplierService.findSupplierById(supplierId))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void createSupplierPersistsWhenNitIsUnique() {
        CreateSupplierRequest request = CreateSupplierRequest.builder().nit("123456789").build();
        when(supplierRepository.findByNit("123456789")).thenReturn(Optional.empty());
        when(supplierMapper.toEntity(request)).thenReturn(supplier);
        when(supplierRepository.save(supplier)).thenReturn(supplier);
        when(supplierMapper.toDto(supplier)).thenReturn(supplierDto);

        assertThat(supplierService.createSupplier(request)).isSameAs(supplierDto);
        verify(supplierRepository).save(supplier);
    }

    @Test
    void createSupplierWithDuplicatedNitThrows() {
        CreateSupplierRequest request = CreateSupplierRequest.builder().nit("123456789").build();
        when(supplierRepository.findByNit("123456789")).thenReturn(Optional.of(supplier));

        assertThatThrownBy(() -> supplierService.createSupplier(request))
                .isInstanceOf(NitAlreadyExistsException.class)
                .hasMessageContaining("123456789");
        verify(supplierRepository, never()).save(any());
    }

    @Test
    void updateSupplierChangesNitWhenItIsNew() {
        UpdateSupplierRequest request = UpdateSupplierRequest.builder().nit("987654321").build();
        when(supplierRepository.findById(supplierId)).thenReturn(Optional.of(supplier));
        when(supplierRepository.existsByNitAndIdNot("987654321", supplierId)).thenReturn(false);
        when(supplierRepository.save(supplier)).thenReturn(supplier);
        when(supplierMapper.toDto(supplier)).thenReturn(supplierDto);

        supplierService.updateSupplier(supplierId, request);

        verify(supplierMapper).updateEntity(request, supplier);
        verify(supplierRepository).save(supplier);
    }

    @Test
    void updateSupplierWithMissingIdThrows() {
        UpdateSupplierRequest request = UpdateSupplierRequest.builder().nit("987654321").build();
        when(supplierRepository.findById(supplierId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> supplierService.updateSupplier(supplierId, request))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void updateSupplierWithDuplicatedNitThrows() {
        UpdateSupplierRequest request = UpdateSupplierRequest.builder().nit("987654321").build();
        when(supplierRepository.findById(supplierId)).thenReturn(Optional.of(supplier));
        when(supplierRepository.existsByNitAndIdNot("987654321", supplierId)).thenReturn(true);

        assertThatThrownBy(() -> supplierService.updateSupplier(supplierId, request))
                .isInstanceOf(NitAlreadyExistsException.class);
        verify(supplierRepository, never()).save(any());
    }

    @Test
    void updateSupplierWithSameNitSkipsUniquenessCheck() {
        UpdateSupplierRequest request = UpdateSupplierRequest.builder().nit("123456789").build();
        when(supplierRepository.findById(supplierId)).thenReturn(Optional.of(supplier));
        when(supplierRepository.save(supplier)).thenReturn(supplier);
        when(supplierMapper.toDto(supplier)).thenReturn(supplierDto);

        supplierService.updateSupplier(supplierId, request);

        verify(supplierRepository, never()).existsByNitAndIdNot(any(), any());
    }

    @Test
    void deleteSupplierRemovesEntity() {
        when(supplierRepository.findById(supplierId)).thenReturn(Optional.of(supplier));

        supplierService.deleteSupplier(supplierId);

        verify(supplierRepository).delete(supplier);
    }

    @Test
    void deleteSupplierWithMissingIdThrows() {
        when(supplierRepository.findById(supplierId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> supplierService.deleteSupplier(supplierId))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void getStatsReturnsCountsByStatus() {
        when(supplierRepository.count()).thenReturn(10L);
        when(supplierRepository.countByIsActive(true)).thenReturn(7L);
        when(supplierRepository.countByIsActive(false)).thenReturn(3L);

        StatusStatsDto stats = supplierService.getStats();

        assertThat(stats.getTotal()).isEqualTo(10L);
        assertThat(stats.getActive()).isEqualTo(7L);
        assertThat(stats.getInactive()).isEqualTo(3L);
    }
}

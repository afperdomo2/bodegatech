package com.afperdomo.bodegatech.module.warehouse;

import com.afperdomo.bodegatech.common.exception.ResourceNotFoundException;
import com.afperdomo.bodegatech.common.exception.WarehouseCodeAlreadyExistsException;
import com.afperdomo.bodegatech.common.response.StatusStatsDto;
import com.afperdomo.bodegatech.module.warehouse.dto.request.CreateWarehouseRequest;
import com.afperdomo.bodegatech.module.warehouse.dto.request.UpdateWarehouseRequest;
import com.afperdomo.bodegatech.module.warehouse.dto.response.WarehouseDto;
import com.afperdomo.bodegatech.module.warehouse.entity.Warehouse;
import com.afperdomo.bodegatech.module.warehouse.mapper.WarehouseMapper;
import com.afperdomo.bodegatech.module.warehouse.repository.WarehouseRepository;
import com.afperdomo.bodegatech.module.warehouse.service.WarehouseService;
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
 * Tests unitarios de {@link WarehouseService}.
 */
@ExtendWith(MockitoExtension.class)
class WarehouseServiceTest {

    @Mock
    private WarehouseRepository warehouseRepository;

    @Mock
    private WarehouseMapper warehouseMapper;

    @InjectMocks
    private WarehouseService warehouseService;

    private UUID warehouseId;
    private Warehouse warehouse;
    private WarehouseDto warehouseDto;

    @BeforeEach
    void setUp() {
        warehouseId = UUID.randomUUID();
        warehouse = Warehouse.builder()
                .name("Bodega Principal")
                .code("BDG-001")
                .location("Planta 1")
                .description("Bodega principal")
                .isActive(true)
                .build();
        warehouse.setId(warehouseId);

        warehouseDto = WarehouseDto.builder()
                .id(warehouseId)
                .name("Bodega Principal")
                .code("BDG-001")
                .build();
    }

    @Test
    void findAllWarehousesWithoutFilterUsesFindAll() {
        Pageable pageable = PageRequest.of(0, 10);
        Page<Warehouse> page = new PageImpl<>(List.of(warehouse), pageable, 1);
        when(warehouseRepository.findAll(pageable)).thenReturn(page);
        when(warehouseMapper.toDto(warehouse)).thenReturn(warehouseDto);

        Page<WarehouseDto> result = warehouseService.findAllWarehouses(pageable, null);

        assertThat(result.getContent()).containsExactly(warehouseDto);
        verify(warehouseRepository).findAll(pageable);
    }

    @Test
    void findAllWarehousesActiveUsesFindAllActive() {
        Pageable pageable = PageRequest.of(0, 10);
        Page<Warehouse> page = new PageImpl<>(List.of(warehouse), pageable, 1);
        when(warehouseRepository.findAllActive(pageable)).thenReturn(page);
        when(warehouseMapper.toDto(warehouse)).thenReturn(warehouseDto);

        warehouseService.findAllWarehouses(pageable, true);

        verify(warehouseRepository).findAllActive(pageable);
    }

    @Test
    void findAllWarehousesInactiveUsesFindAllInactive() {
        Pageable pageable = PageRequest.of(0, 10);
        Page<Warehouse> page = new PageImpl<>(List.of(warehouse), pageable, 1);
        when(warehouseRepository.findAllInactive(pageable)).thenReturn(page);
        when(warehouseMapper.toDto(warehouse)).thenReturn(warehouseDto);

        warehouseService.findAllWarehouses(pageable, false);

        verify(warehouseRepository).findAllInactive(pageable);
    }

    @Test
    void findWarehouseByIdReturnsDto() {
        when(warehouseRepository.findById(warehouseId)).thenReturn(Optional.of(warehouse));
        when(warehouseMapper.toDto(warehouse)).thenReturn(warehouseDto);

        assertThat(warehouseService.findWarehouseById(warehouseId)).isSameAs(warehouseDto);
    }

    @Test
    void findWarehouseByIdWithMissingIdThrows() {
        when(warehouseRepository.findById(warehouseId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> warehouseService.findWarehouseById(warehouseId))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void createWarehousePersistsWhenCodeIsUnique() {
        CreateWarehouseRequest request = CreateWarehouseRequest.builder().code("BDG-001").build();
        when(warehouseRepository.findByCode("BDG-001")).thenReturn(Optional.empty());
        when(warehouseMapper.toEntity(request)).thenReturn(warehouse);
        when(warehouseRepository.save(warehouse)).thenReturn(warehouse);
        when(warehouseMapper.toDto(warehouse)).thenReturn(warehouseDto);

        assertThat(warehouseService.createWarehouse(request)).isSameAs(warehouseDto);
        verify(warehouseRepository).save(warehouse);
    }

    @Test
    void createWarehouseWithDuplicatedCodeThrows() {
        CreateWarehouseRequest request = CreateWarehouseRequest.builder().code("BDG-001").build();
        when(warehouseRepository.findByCode("BDG-001")).thenReturn(Optional.of(warehouse));

        assertThatThrownBy(() -> warehouseService.createWarehouse(request))
                .isInstanceOf(WarehouseCodeAlreadyExistsException.class)
                .hasMessageContaining("BDG-001");
        verify(warehouseRepository, never()).save(any());
    }

    @Test
    void updateWarehouseChangesCodeWhenItIsNew() {
        UpdateWarehouseRequest request = UpdateWarehouseRequest.builder().code("BDG-002").build();
        when(warehouseRepository.findById(warehouseId)).thenReturn(Optional.of(warehouse));
        when(warehouseRepository.existsByCodeAndIdNot("BDG-002", warehouseId)).thenReturn(false);
        when(warehouseRepository.save(warehouse)).thenReturn(warehouse);
        when(warehouseMapper.toDto(warehouse)).thenReturn(warehouseDto);

        warehouseService.updateWarehouse(warehouseId, request);

        verify(warehouseMapper).updateEntity(request, warehouse);
        verify(warehouseRepository).save(warehouse);
    }

    @Test
    void updateWarehouseWithMissingIdThrows() {
        UpdateWarehouseRequest request = UpdateWarehouseRequest.builder().code("BDG-002").build();
        when(warehouseRepository.findById(warehouseId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> warehouseService.updateWarehouse(warehouseId, request))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void updateWarehouseWithDuplicatedCodeThrows() {
        UpdateWarehouseRequest request = UpdateWarehouseRequest.builder().code("BDG-002").build();
        when(warehouseRepository.findById(warehouseId)).thenReturn(Optional.of(warehouse));
        when(warehouseRepository.existsByCodeAndIdNot("BDG-002", warehouseId)).thenReturn(true);

        assertThatThrownBy(() -> warehouseService.updateWarehouse(warehouseId, request))
                .isInstanceOf(WarehouseCodeAlreadyExistsException.class);
        verify(warehouseRepository, never()).save(any());
    }

    @Test
    void updateWarehouseWithSameCodeSkipsUniquenessCheck() {
        UpdateWarehouseRequest request = UpdateWarehouseRequest.builder().code("BDG-001").build();
        when(warehouseRepository.findById(warehouseId)).thenReturn(Optional.of(warehouse));
        when(warehouseRepository.save(warehouse)).thenReturn(warehouse);
        when(warehouseMapper.toDto(warehouse)).thenReturn(warehouseDto);

        warehouseService.updateWarehouse(warehouseId, request);

        verify(warehouseRepository, never()).existsByCodeAndIdNot(any(), any());
    }

    @Test
    void deleteWarehouseRemovesEntity() {
        when(warehouseRepository.findById(warehouseId)).thenReturn(Optional.of(warehouse));

        warehouseService.deleteWarehouse(warehouseId);

        verify(warehouseRepository).delete(warehouse);
    }

    @Test
    void deleteWarehouseWithMissingIdThrows() {
        when(warehouseRepository.findById(warehouseId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> warehouseService.deleteWarehouse(warehouseId))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void getStatsReturnsCountsByStatus() {
        when(warehouseRepository.count()).thenReturn(10L);
        when(warehouseRepository.countByIsActive(true)).thenReturn(6L);
        when(warehouseRepository.countByIsActive(false)).thenReturn(4L);

        StatusStatsDto stats = warehouseService.getStats();

        assertThat(stats.getTotal()).isEqualTo(10L);
        assertThat(stats.getActive()).isEqualTo(6L);
        assertThat(stats.getInactive()).isEqualTo(4L);
    }
}

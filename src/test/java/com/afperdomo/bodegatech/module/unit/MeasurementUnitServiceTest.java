package com.afperdomo.bodegatech.module.unit;

import com.afperdomo.bodegatech.common.exception.BusinessException;
import com.afperdomo.bodegatech.common.exception.ResourceNotFoundException;
import com.afperdomo.bodegatech.common.response.StatusStatsDto;
import com.afperdomo.bodegatech.module.unit.dto.request.CreateMeasurementUnitRequest;
import com.afperdomo.bodegatech.module.unit.dto.request.UpdateMeasurementUnitRequest;
import com.afperdomo.bodegatech.module.unit.dto.response.MeasurementUnitDetail;
import com.afperdomo.bodegatech.module.unit.dto.response.MeasurementUnitDto;
import com.afperdomo.bodegatech.module.unit.dto.response.MeasurementUnitRelatedDto;
import com.afperdomo.bodegatech.module.unit.dto.response.MeasurementUnitSummaryDto;
import com.afperdomo.bodegatech.module.unit.entity.MeasurementUnit;
import com.afperdomo.bodegatech.module.unit.enums.UnitType;
import com.afperdomo.bodegatech.module.unit.mapper.MeasurementUnitMapper;
import com.afperdomo.bodegatech.module.unit.repository.MeasurementUnitRepository;
import com.afperdomo.bodegatech.module.unit.service.MeasurementUnitService;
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
import org.springframework.data.jpa.domain.Specification;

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
 * Tests unitarios de {@link MeasurementUnitService}.
 * Cubre las invariantes de unidad base / derivada y la inmutabilidad de la relación.
 */
@ExtendWith(MockitoExtension.class)
class MeasurementUnitServiceTest {

    @Mock
    private MeasurementUnitRepository unitRepository;

    @Mock
    private MeasurementUnitMapper unitMapper;

    @InjectMocks
    private MeasurementUnitService service;

    private UUID unitId;
    private UUID baseUnitId;
    private MeasurementUnit baseUnit;
    private MeasurementUnit derivedUnit;
    private MeasurementUnitSummaryDto summaryDto;
    private MeasurementUnitDetail detail;
    private MeasurementUnitDto unitDto;

    @BeforeEach
    void setUp() {
        unitId = UUID.randomUUID();
        baseUnitId = UUID.randomUUID();

        baseUnit = MeasurementUnit.builder()
                .name("Kilogramo")
                .abbreviation("kg")
                .type(UnitType.MASS)
                .isActive(true)
                .isBaseUnit(true)
                .build();
        baseUnit.setId(baseUnitId);

        derivedUnit = MeasurementUnit.builder()
                .name("Gramo")
                .abbreviation("g")
                .type(UnitType.MASS)
                .isActive(true)
                .isBaseUnit(false)
                .baseUnit(baseUnit)
                .conversionFactor(new BigDecimal("0.0010000000"))
                .build();
        derivedUnit.setId(unitId);

        summaryDto = MeasurementUnitSummaryDto.builder().id(baseUnitId).name("Kilogramo").build();
        detail = MeasurementUnitDetail.builder().id(baseUnitId).name("Kilogramo").build();
        unitDto = MeasurementUnitDto.builder().id(baseUnitId).name("Kilogramo").build();
    }

    // -------------------------------------------------------------------------
    // Consultas
    // -------------------------------------------------------------------------

    @Test
    void findAllUnitsWithoutFiltersReturnsPage() {
        Pageable pageable = PageRequest.of(0, 10);
        Page<MeasurementUnit> page = new PageImpl<>(List.of(baseUnit), pageable, 1);
        when(unitRepository.findAll(any(Specification.class), eq(pageable))).thenReturn(page);
        when(unitMapper.toSummaryDto(baseUnit)).thenReturn(summaryDto);

        Page<MeasurementUnitSummaryDto> result = service.findAllUnits(pageable, null, null, null);

        assertThat(result.getContent()).containsExactly(summaryDto);
    }

    @Test
    void findAllUnitsWithActiveAndBaseFiltersReturnsPage() {
        Pageable pageable = PageRequest.of(0, 10);
        Page<MeasurementUnit> page = new PageImpl<>(List.of(baseUnit), pageable, 1);
        when(unitRepository.findAll(any(Specification.class), eq(pageable))).thenReturn(page);
        when(unitMapper.toSummaryDto(baseUnit)).thenReturn(summaryDto);

        service.findAllUnits(pageable, true, true, UnitType.MASS);

        verify(unitRepository).findAll(any(Specification.class), eq(pageable));
    }

    @Test
    void findUnitByIdReturnsDetail() {
        when(unitRepository.findById(baseUnitId)).thenReturn(Optional.of(baseUnit));
        when(unitMapper.toDetail(baseUnit)).thenReturn(detail);

        assertThat(service.findUnitById(baseUnitId)).isSameAs(detail);
    }

    @Test
    void findUnitByIdWithMissingIdThrows() {
        when(unitRepository.findById(baseUnitId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.findUnitById(baseUnitId))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    // -------------------------------------------------------------------------
    // Creación
    // -------------------------------------------------------------------------

    @Test
    void createBaseUnitSucceedsWithoutBaseReference() {
        CreateMeasurementUnitRequest request = baseRequest();
        MeasurementUnit entity = MeasurementUnit.builder()
                .name("Kilogramo")
                .abbreviation("kg")
                .type(UnitType.MASS)
                .isBaseUnit(true)
                .build();

        stubUniqueNameAndAbbreviation("Kilogramo", "kg");
        when(unitMapper.toEntity(request)).thenReturn(entity);
        when(unitRepository.save(entity)).thenReturn(entity);
        when(unitMapper.toDto(entity)).thenReturn(unitDto);

        MeasurementUnitDto result = service.createUnit(request);

        assertThat(result).isSameAs(unitDto);
        verify(unitRepository, never()).findById(any());
    }

    @Test
    void createDerivedUnitLinksBaseUnit() {
        CreateMeasurementUnitRequest request = derivedRequest(baseUnitId);
        MeasurementUnit entity = MeasurementUnit.builder()
                .name("Gramo")
                .abbreviation("g")
                .type(UnitType.MASS)
                .isBaseUnit(false)
                .conversionFactor(new BigDecimal("0.001"))
                .build();

        stubUniqueNameAndAbbreviation("Gramo", "g");
        when(unitRepository.findById(baseUnitId)).thenReturn(Optional.of(baseUnit));
        when(unitMapper.toEntity(request)).thenReturn(entity);
        when(unitRepository.save(entity)).thenReturn(entity);
        when(unitMapper.toDto(entity)).thenReturn(unitDto);

        service.createUnit(request);

        assertThat(entity.getBaseUnit()).isSameAs(baseUnit);
        verify(unitRepository).save(entity);
    }

    @Test
    void createUnitWithDuplicatedNameThrows() {
        CreateMeasurementUnitRequest request = baseRequest();
        when(unitRepository.findByNameIgnoreCase("Kilogramo")).thenReturn(Optional.of(baseUnit));

        assertThatThrownBy(() -> service.createUnit(request))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Kilogramo");
        verify(unitRepository, never()).save(any());
    }

    @Test
    void createUnitWithDuplicatedAbbreviationThrows() {
        CreateMeasurementUnitRequest request = baseRequest();
        when(unitRepository.findByNameIgnoreCase("Kilogramo")).thenReturn(Optional.empty());
        when(unitRepository.findByAbbreviationIgnoreCase("kg")).thenReturn(Optional.of(baseUnit));

        assertThatThrownBy(() -> service.createUnit(request))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("kg");
        verify(unitRepository, never()).save(any());
    }

    @Test
    void createBaseUnitWithBaseUnitIdThrows() {
        CreateMeasurementUnitRequest request = CreateMeasurementUnitRequest.builder()
                .name("Kilogramo")
                .abbreviation("kg")
                .type(UnitType.MASS)
                .isBaseUnit(true)
                .baseUnitId(baseUnitId)
                .build();
        stubUniqueNameAndAbbreviation("Kilogramo", "kg");

        assertThatThrownBy(() -> service.createUnit(request))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("unidad base");
    }

    @Test
    void createBaseUnitWithConversionFactorThrows() {
        CreateMeasurementUnitRequest request = CreateMeasurementUnitRequest.builder()
                .name("Kilogramo")
                .abbreviation("kg")
                .type(UnitType.MASS)
                .isBaseUnit(true)
                .conversionFactor(BigDecimal.ONE)
                .build();
        stubUniqueNameAndAbbreviation("Kilogramo", "kg");

        assertThatThrownBy(() -> service.createUnit(request))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("unidad base");
    }

    @Test
    void createDerivedUnitWithoutBaseUnitIdThrows() {
        CreateMeasurementUnitRequest request = CreateMeasurementUnitRequest.builder()
                .name("Gramo")
                .abbreviation("g")
                .type(UnitType.MASS)
                .isBaseUnit(false)
                .conversionFactor(BigDecimal.ONE)
                .build();
        stubUniqueNameAndAbbreviation("Gramo", "g");

        assertThatThrownBy(() -> service.createUnit(request))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("baseUnitId");
    }

    @Test
    void createDerivedUnitWithoutConversionFactorThrows() {
        CreateMeasurementUnitRequest request = CreateMeasurementUnitRequest.builder()
                .name("Gramo")
                .abbreviation("g")
                .type(UnitType.MASS)
                .isBaseUnit(false)
                .baseUnitId(baseUnitId)
                .build();
        stubUniqueNameAndAbbreviation("Gramo", "g");

        assertThatThrownBy(() -> service.createUnit(request))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("conversionFactor");
    }

    @Test
    void createDerivedUnitWithMissingBaseUnitThrows() {
        CreateMeasurementUnitRequest request = derivedRequest(baseUnitId);
        stubUniqueNameAndAbbreviation("Gramo", "g");
        when(unitRepository.findById(baseUnitId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.createUnit(request))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void createDerivedUnitWhenBaseIsNotBaseUnitThrows() {
        CreateMeasurementUnitRequest request = derivedRequest(baseUnitId);
        MeasurementUnit notBase = MeasurementUnit.builder()
                .name("Libra")
                .abbreviation("lb")
                .type(UnitType.MASS)
                .isActive(true)
                .isBaseUnit(false)
                .build();
        stubUniqueNameAndAbbreviation("Gramo", "g");
        when(unitRepository.findById(baseUnitId)).thenReturn(Optional.of(notBase));

        assertThatThrownBy(() -> service.createUnit(request))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("isBaseUnit");
    }

    @Test
    void createDerivedUnitWithInactiveBaseThrows() {
        CreateMeasurementUnitRequest request = derivedRequest(baseUnitId);
        baseUnit.setIsActive(false);
        stubUniqueNameAndAbbreviation("Gramo", "g");
        when(unitRepository.findById(baseUnitId)).thenReturn(Optional.of(baseUnit));

        assertThatThrownBy(() -> service.createUnit(request))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("activa");
    }

    @Test
    void createDerivedUnitWithDifferentTypeThrows() {
        CreateMeasurementUnitRequest request = derivedRequest(baseUnitId);
        baseUnit.setType(UnitType.VOLUME);
        stubUniqueNameAndAbbreviation("Gramo", "g");
        when(unitRepository.findById(baseUnitId)).thenReturn(Optional.of(baseUnit));

        assertThatThrownBy(() -> service.createUnit(request))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("mismo tipo");
    }

    // -------------------------------------------------------------------------
    // Actualización
    // -------------------------------------------------------------------------

    @Test
    void updateUnitChangesNameAndAbbreviationWhenTheyAreNew() {
        UpdateMeasurementUnitRequest request = UpdateMeasurementUnitRequest.builder()
                .name("Gramo actualizado")
                .abbreviation("gr")
                .build();
        when(unitRepository.findById(unitId)).thenReturn(Optional.of(derivedUnit));
        when(unitRepository.findByNameIgnoreCase("Gramo actualizado")).thenReturn(Optional.empty());
        when(unitRepository.findByAbbreviationIgnoreCase("gr")).thenReturn(Optional.empty());
        when(unitRepository.save(derivedUnit)).thenReturn(derivedUnit);
        when(unitMapper.toDto(derivedUnit)).thenReturn(unitDto);

        service.updateUnit(unitId, request);

        verify(unitMapper).updateEntity(request, derivedUnit);
        verify(unitRepository).save(derivedUnit);
    }

    @Test
    void updateUnitWithMissingIdThrows() {
        UpdateMeasurementUnitRequest request = UpdateMeasurementUnitRequest.builder().name("Gramo").build();
        when(unitRepository.findById(unitId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.updateUnit(unitId, request))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void updateUnitWithDuplicatedNameThrows() {
        UpdateMeasurementUnitRequest request = UpdateMeasurementUnitRequest.builder().name("Libra").build();
        when(unitRepository.findById(unitId)).thenReturn(Optional.of(derivedUnit));
        when(unitRepository.findByNameIgnoreCase("Libra")).thenReturn(Optional.of(baseUnit));

        assertThatThrownBy(() -> service.updateUnit(unitId, request))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Libra");
        verify(unitRepository, never()).save(any());
    }

    @Test
    void updateUnitWithSameNameSkipsNameCheck() {
        UpdateMeasurementUnitRequest request = UpdateMeasurementUnitRequest.builder().name("Gramo").build();
        when(unitRepository.findById(unitId)).thenReturn(Optional.of(derivedUnit));
        when(unitRepository.save(derivedUnit)).thenReturn(derivedUnit);
        when(unitMapper.toDto(derivedUnit)).thenReturn(unitDto);

        service.updateUnit(unitId, request);

        verify(unitRepository, never()).findByNameIgnoreCase(any());
    }

    @Test
    void updateUnitWithDuplicatedAbbreviationThrows() {
        UpdateMeasurementUnitRequest request = UpdateMeasurementUnitRequest.builder().abbreviation("kg").build();
        when(unitRepository.findById(unitId)).thenReturn(Optional.of(derivedUnit));
        when(unitRepository.findByAbbreviationIgnoreCase("kg")).thenReturn(Optional.of(baseUnit));

        assertThatThrownBy(() -> service.updateUnit(unitId, request))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("kg");
        verify(unitRepository, never()).save(any());
    }

    @Test
    void updateUnitWithSameAbbreviationSkipsAbbreviationCheck() {
        UpdateMeasurementUnitRequest request = UpdateMeasurementUnitRequest.builder().abbreviation("g").build();
        when(unitRepository.findById(unitId)).thenReturn(Optional.of(derivedUnit));
        when(unitRepository.save(derivedUnit)).thenReturn(derivedUnit);
        when(unitMapper.toDto(derivedUnit)).thenReturn(unitDto);

        service.updateUnit(unitId, request);

        verify(unitRepository, never()).findByAbbreviationIgnoreCase(any());
    }

    @Test
    void updateUnitCannotChangeIsBaseUnit() {
        UpdateMeasurementUnitRequest request = UpdateMeasurementUnitRequest.builder().isBaseUnit(false).build();
        when(unitRepository.findById(baseUnitId)).thenReturn(Optional.of(baseUnit));

        assertThatThrownBy(() -> service.updateUnit(baseUnitId, request))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("isBaseUnit");
        verify(unitRepository, never()).save(any());
    }

    @Test
    void updateUnitCannotChangeBaseUnitId() {
        UpdateMeasurementUnitRequest request = UpdateMeasurementUnitRequest.builder()
                .baseUnitId(UUID.randomUUID())
                .build();
        when(unitRepository.findById(unitId)).thenReturn(Optional.of(derivedUnit));

        assertThatThrownBy(() -> service.updateUnit(unitId, request))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("baseUnitId");
        verify(unitRepository, never()).save(any());
    }

    @Test
    void updateBaseUnitCannotSetConversionFactor() {
        UpdateMeasurementUnitRequest request = UpdateMeasurementUnitRequest.builder()
                .conversionFactor(new BigDecimal("2.0"))
                .build();
        when(unitRepository.findById(baseUnitId)).thenReturn(Optional.of(baseUnit));

        assertThatThrownBy(() -> service.updateUnit(baseUnitId, request))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("conversionFactor");
        verify(unitRepository, never()).save(any());
    }

    @Test
    void updateUnitAppliesIsActive() {
        UpdateMeasurementUnitRequest request = UpdateMeasurementUnitRequest.builder().isActive(false).build();
        when(unitRepository.findById(unitId)).thenReturn(Optional.of(derivedUnit));
        when(unitRepository.save(derivedUnit)).thenReturn(derivedUnit);
        when(unitMapper.toDto(derivedUnit)).thenReturn(unitDto);

        service.updateUnit(unitId, request);

        assertThat(derivedUnit.getIsActive()).isFalse();
        verify(unitRepository).save(derivedUnit);
    }

    @Test
    void updateUnitWithEmptyRequestStillSaves() {
        UpdateMeasurementUnitRequest request = UpdateMeasurementUnitRequest.builder().build();
        when(unitRepository.findById(unitId)).thenReturn(Optional.of(derivedUnit));
        when(unitRepository.save(derivedUnit)).thenReturn(derivedUnit);
        when(unitMapper.toDto(derivedUnit)).thenReturn(unitDto);

        service.updateUnit(unitId, request);

        verify(unitMapper).updateEntity(request, derivedUnit);
        verify(unitRepository).save(derivedUnit);
    }

    // -------------------------------------------------------------------------
    // Eliminación
    // -------------------------------------------------------------------------

    @Test
    void deleteUnitWithoutDerivedUnitsSucceeds() {
        when(unitRepository.findById(unitId)).thenReturn(Optional.of(derivedUnit));
        when(unitRepository.countByBaseUnitId(unitId)).thenReturn(0L);

        service.deleteUnit(unitId);

        verify(unitRepository).delete(derivedUnit);
    }

    @Test
    void deleteUnitWithMissingIdThrows() {
        when(unitRepository.findById(unitId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.deleteUnit(unitId))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void deleteUnitWithDerivedUnitsThrows() {
        when(unitRepository.findById(baseUnitId)).thenReturn(Optional.of(baseUnit));
        when(unitRepository.countByBaseUnitId(baseUnitId)).thenReturn(2L);

        assertThatThrownBy(() -> service.deleteUnit(baseUnitId))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("2");
        verify(unitRepository, never()).delete(any(MeasurementUnit.class));
    }

    // -------------------------------------------------------------------------
    // Unidades relacionadas
    // -------------------------------------------------------------------------

    @Test
    void findRelatedUnitsReturnsMappedList() {
        MeasurementUnitRelatedDto relatedDto = MeasurementUnitRelatedDto.builder()
                .id(unitId)
                .name("Gramo")
                .abbreviation("g")
                .build();

        when(unitRepository.findById(baseUnitId)).thenReturn(Optional.of(baseUnit));
        when(unitRepository.findActiveByBaseUnitIdOrderByConversionFactor(baseUnitId))
                .thenReturn(List.of(derivedUnit));
        when(unitMapper.toRelatedDto(derivedUnit)).thenReturn(relatedDto);

        List<MeasurementUnitRelatedDto> result = service.findRelatedUnits(baseUnitId);

        assertThat(result).containsExactly(relatedDto);
    }

    @Test
    void findRelatedUnitsWithMissingBaseThrows() {
        when(unitRepository.findById(baseUnitId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.findRelatedUnits(baseUnitId))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void findRelatedUnitsWithNonBaseUnitThrows() {
        when(unitRepository.findById(unitId)).thenReturn(Optional.of(derivedUnit));

        assertThatThrownBy(() -> service.findRelatedUnits(unitId))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("no es una unidad base");
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private CreateMeasurementUnitRequest baseRequest() {
        return CreateMeasurementUnitRequest.builder()
                .name("Kilogramo")
                .abbreviation("kg")
                .type(UnitType.MASS)
                .isBaseUnit(true)
                .build();
    }

    private CreateMeasurementUnitRequest derivedRequest(UUID baseId) {
        return CreateMeasurementUnitRequest.builder()
                .name("Gramo")
                .abbreviation("g")
                .type(UnitType.MASS)
                .isBaseUnit(false)
                .baseUnitId(baseId)
                .conversionFactor(new BigDecimal("0.001"))
                .build();
    }

    @Test
    void getStatsReturnsCountsByStatus() {
        when(unitRepository.count()).thenReturn(12L);
        when(unitRepository.countByIsActive(true)).thenReturn(9L);
        when(unitRepository.countByIsActive(false)).thenReturn(3L);

        StatusStatsDto stats = service.getStats();

        assertThat(stats.getTotal()).isEqualTo(12L);
        assertThat(stats.getActive()).isEqualTo(9L);
        assertThat(stats.getInactive()).isEqualTo(3L);
    }

    private void stubUniqueNameAndAbbreviation(String name, String abbreviation) {
        when(unitRepository.findByNameIgnoreCase(name)).thenReturn(Optional.empty());
        when(unitRepository.findByAbbreviationIgnoreCase(abbreviation)).thenReturn(Optional.empty());
    }
}

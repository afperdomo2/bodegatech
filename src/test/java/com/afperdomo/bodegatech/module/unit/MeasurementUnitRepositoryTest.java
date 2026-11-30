package com.afperdomo.bodegatech.module.unit;

import com.afperdomo.bodegatech.module.unit.entity.MeasurementUnit;
import com.afperdomo.bodegatech.module.unit.enums.UnitType;
import com.afperdomo.bodegatech.module.unit.repository.MeasurementUnitRepository;
import com.afperdomo.bodegatech.support.AbstractPostgresIntegrationSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests de integración de {@link MeasurementUnitRepository} contra PostgreSQL real.
 */
class MeasurementUnitRepositoryTest extends AbstractPostgresIntegrationSupport {

    @Autowired
    private MeasurementUnitRepository unitRepository;

    @Test
    void findByIdActiveReturnsActiveAndExcludesInactive() {
        MeasurementUnit active = unitRepository.save(baseUnit("Activa", UnitType.MASS, true));
        MeasurementUnit inactive = unitRepository.save(baseUnit("Inactiva", UnitType.MASS, false));

        assertThat(unitRepository.findByIdActive(active.getId())).isPresent();
        assertThat(unitRepository.findByIdActive(inactive.getId())).isEmpty();
    }

    @Test
    void allExistAndActiveRequiresEveryIdToBeActive() {
        MeasurementUnit base = unitRepository.save(baseUnit("Base", UnitType.MASS, true));
        MeasurementUnit derived = unitRepository.save(derivedUnit("Derivada", base, "0.001", true));
        MeasurementUnit inactive = unitRepository.save(derivedUnit("Inactiva", base, "0.5", false));

        assertThat(unitRepository.allExistAndActive(List.of(base.getId(), derived.getId()))).isTrue();
        assertThat(unitRepository.allExistAndActive(List.of(base.getId(), inactive.getId()))).isFalse();
        assertThat(unitRepository.allExistAndActive(List.of(base.getId(), UUID.randomUUID()))).isFalse();
    }

    @Test
    void findBaseUnitByTypeReturnsActiveBaseUnitOfThatType() {
        MeasurementUnit activeBase = unitRepository.save(baseUnit("Base activa", UnitType.MASS, true));
        unitRepository.save(baseUnit("Base inactiva", UnitType.MASS, false));
        unitRepository.save(derivedUnit("Derivada activa", activeBase, "0.001", true));

        assertThat(unitRepository.findBaseUnitByType(UnitType.MASS))
                .contains(activeBase);
        assertThat(unitRepository.findBaseUnitByType(UnitType.VOLUME)).isEmpty();
    }

    @Test
    void existsBaseUnitByTypeReflectsActiveBaseUnits() {
        unitRepository.save(baseUnit("Base masa", UnitType.MASS, true));

        assertThat(unitRepository.existsBaseUnitByType(UnitType.MASS)).isTrue();
        assertThat(unitRepository.existsBaseUnitByType(UnitType.VOLUME)).isFalse();
    }

    @Test
    void findActiveByBaseUnitIdOrdersByConversionFactorAndExcludesInactive() {
        MeasurementUnit base = unitRepository.save(baseUnit("Base", UnitType.MASS, true));
        MeasurementUnit small = unitRepository.save(derivedUnit("Pequeña", base, "0.001", true));
        MeasurementUnit large = unitRepository.save(derivedUnit("Grande", base, "1000", true));
        unitRepository.save(derivedUnit("Inactiva", base, "0.5", false));

        List<MeasurementUnit> result =
                unitRepository.findActiveByBaseUnitIdOrderByConversionFactor(base.getId());

        assertThat(result).hasSize(2);
        assertThat(result.get(0).getId()).isEqualTo(small.getId());
        assertThat(result.get(0).getConversionFactor()).isEqualByComparingTo("0.001");
        assertThat(result.get(1).getId()).isEqualTo(large.getId());
        assertThat(result.get(1).getConversionFactor()).isEqualByComparingTo("1000");
    }

    @Test
    void countByBaseUnitIdCountsActiveAndInactiveDerivedUnits() {
        MeasurementUnit base = unitRepository.save(baseUnit("Base", UnitType.MASS, true));
        unitRepository.save(derivedUnit("Derivada 1", base, "0.001", true));
        unitRepository.save(derivedUnit("Derivada 2", base, "0.5", false));

        assertThat(unitRepository.countByBaseUnitId(base.getId())).isEqualTo(2L);
        assertThat(unitRepository.countByBaseUnitId(UUID.randomUUID())).isZero();
    }

    private MeasurementUnit baseUnit(String name, UnitType type, boolean active) {
        return MeasurementUnit.builder()
                .name(name + " " + shortId())
                .abbreviation("b" + shortId())
                .type(type)
                .isBaseUnit(true)
                .isActive(active)
                .build();
    }

    private MeasurementUnit derivedUnit(String name, MeasurementUnit base, String factor, boolean active) {
        return MeasurementUnit.builder()
                .name(name + " " + shortId())
                .abbreviation("d" + shortId())
                .type(base.getType())
                .isBaseUnit(false)
                .baseUnit(base)
                .conversionFactor(new BigDecimal(factor))
                .isActive(active)
                .build();
    }

    private String shortId() {
        return UUID.randomUUID().toString().substring(0, 8);
    }
}

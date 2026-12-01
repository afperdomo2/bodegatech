import {
  MOVEMENT_TYPE_OPTIONS,
  MovementType,
  getMovementTypeLabel,
  getMovementTypeOption,
  isStockIncrease,
} from './movement-type.constants';
import { UNIT_TYPE_OPTIONS, UnitType, getUnitTypeLabel } from './unit-type.constants';

describe('Constants', () => {
  describe('MOVEMENT_TYPE_OPTIONS', () => {
    it('contiene una opción por cada tipo de movimiento', () => {
      expect(MOVEMENT_TYPE_OPTIONS).toHaveLength(6);

      const values = MOVEMENT_TYPE_OPTIONS.map((option) => option.value);
      expect(values).toEqual([
        MovementType.PURCHASE_ENTRY,
        MovementType.SALE_EXIT,
        MovementType.TRANSFER_ENTRY,
        MovementType.TRANSFER_EXIT,
        MovementType.ADJUSTMENT_POS,
        MovementType.ADJUSTMENT_NEG,
      ]);
    });

    it('cada opción tiene etiqueta, descripción, icono y color', () => {
      for (const option of MOVEMENT_TYPE_OPTIONS) {
        expect(option.label.length).toBeGreaterThan(0);
        expect(option.description.length).toBeGreaterThan(0);
        expect(option.icon.length).toBeGreaterThan(0);
        expect(option.color.length).toBeGreaterThan(0);
      }
    });

    it('getMovementTypeLabel retorna la etiqueta del tipo', () => {
      expect(getMovementTypeLabel(MovementType.PURCHASE_ENTRY)).toBe('Entrada por compra');
      expect(getMovementTypeLabel(MovementType.ADJUSTMENT_NEG)).toBe('Ajuste negativo');
    });

    it('getMovementTypeLabel cae al valor del enum si el tipo no está registrado', () => {
      const unknownType = 'UNKNOWN_TYPE' as MovementType;

      expect(getMovementTypeLabel(unknownType)).toBe('UNKNOWN_TYPE');
    });

    it('getMovementTypeOption retorna la opción completa o undefined', () => {
      expect(getMovementTypeOption(MovementType.SALE_EXIT)?.icon).toBe('point_of_sale');
      expect(getMovementTypeOption('UNKNOWN_TYPE' as MovementType)).toBeUndefined();
    });

    it('isStockIncrease marca entradas y ajustes positivos', () => {
      expect(isStockIncrease(MovementType.PURCHASE_ENTRY)).toBe(true);
      expect(isStockIncrease(MovementType.TRANSFER_ENTRY)).toBe(true);
      expect(isStockIncrease(MovementType.ADJUSTMENT_POS)).toBe(true);
      expect(isStockIncrease(MovementType.SALE_EXIT)).toBe(false);
      expect(isStockIncrease(MovementType.TRANSFER_EXIT)).toBe(false);
      expect(isStockIncrease(MovementType.ADJUSTMENT_NEG)).toBe(false);
    });
  });

  describe('UNIT_TYPE_OPTIONS', () => {
    it('contiene una opción por cada tipo de unidad', () => {
      expect(UNIT_TYPE_OPTIONS).toHaveLength(7);

      const values = UNIT_TYPE_OPTIONS.map((option) => option.value);
      expect(values).toEqual([
        UnitType.MASS,
        UnitType.VOLUME,
        UnitType.LENGTH,
        UnitType.AREA,
        UnitType.QUANTITY,
        UnitType.TIME,
        UnitType.TEMPERATURE,
      ]);
    });

    it('getUnitTypeLabel retorna la etiqueta del tipo', () => {
      expect(getUnitTypeLabel(UnitType.MASS)).toBe('Masa');
      expect(getUnitTypeLabel(UnitType.TEMPERATURE)).toBe('Temperatura');
    });

    it('getUnitTypeLabel cae al valor del enum si el tipo no está registrado', () => {
      expect(getUnitTypeLabel('UNKNOWN_TYPE' as UnitType)).toBe('UNKNOWN_TYPE');
    });
  });
});

import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { UnitService } from './unit.service';
import { ApiService } from './api';
import { ok, pagedOk, statusStats, unit, unitDetail, unitRelated } from '../../../testing/fixtures';
import { mockApiService } from '../../../testing/mocks';
import { UnitType } from '../constants/unit-type.constants';

describe('UnitService', () => {
  let service: UnitService;
  let api: ReturnType<typeof mockApiService>;

  beforeEach(() => {
    api = mockApiService();
    TestBed.configureTestingModule({
      providers: [UnitService, { provide: ApiService, useValue: api }],
    });
    service = TestBed.inject(UnitService);
  });

  it('getAll usa página, tamaño, orden y dirección por defecto', () => {
    api.get.mockReturnValue(of(pagedOk([unit()])));

    service.getAll().subscribe();

    expect(api.get).toHaveBeenCalledWith('/units?page=1&size=10&sortBy=createdAt&direction=DESC');
  });

  it('getAll agrega los filtros isActive, isBase y type en ese orden', () => {
    api.get.mockReturnValue(of(pagedOk([unit()])));

    service.getAll(2, 20, true, false, UnitType.MASS, 'name', 'asc').subscribe();

    expect(api.get).toHaveBeenCalledWith(
      '/units?page=2&size=20&sortBy=name&direction=ASC&isActive=true&isBase=false&type=MASS',
    );
  });

  it('getAll omite los filtros opcionales no informados', () => {
    api.get.mockReturnValue(of(pagedOk([])));

    service.getAll(1, 10, null, undefined, undefined).subscribe();

    expect(api.get).toHaveBeenCalledWith('/units?page=1&size=10&sortBy=createdAt&direction=DESC');
  });

  it('getStats consulta el conteo por estado', () => {
    api.get.mockReturnValue(of(ok(statusStats())));

    service.getStats().subscribe();

    expect(api.get).toHaveBeenCalledWith('/units/stats');
  });

  it('getBaseUnitsOfType filtra unidades base por tipo', () => {
    api.get.mockReturnValue(of(pagedOk([unit()])));

    service.getBaseUnitsOfType(UnitType.VOLUME).subscribe();

    expect(api.get).toHaveBeenCalledWith('/units?isBase=true&type=VOLUME&size=100');
  });

  it('getById consulta el detalle por id', () => {
    api.get.mockReturnValue(of(ok(unitDetail())));

    service.getById('unit-1').subscribe();

    expect(api.get).toHaveBeenCalledWith('/units/unit-1');
  });

  it('create hace POST del request', () => {
    const request = {
      name: 'Kilogramo',
      abbreviation: 'kg',
      type: UnitType.MASS,
      isBaseUnit: true,
    };
    api.post.mockReturnValue(of(ok(unit())));

    service.create(request).subscribe();

    expect(api.post).toHaveBeenCalledWith('/units', request);
  });

  it('update hace PATCH del request parcial', () => {
    const request = { abbreviation: 'kgm' };
    api.patch.mockReturnValue(of(ok(unit())));

    service.update('unit-1', request).subscribe();

    expect(api.patch).toHaveBeenCalledWith('/units/unit-1', request);
  });

  it('delete hace DELETE por id', () => {
    api.delete.mockReturnValue(of(void 0));

    service.delete('unit-1').subscribe();

    expect(api.delete).toHaveBeenCalledWith('/units/unit-1');
  });

  it('getRelated consulta las unidades derivadas de la unidad base', () => {
    api.get.mockReturnValue(of(ok([unitRelated()])));

    service.getRelated('unit-1').subscribe();

    expect(api.get).toHaveBeenCalledWith('/units/unit-1/related');
  });
});

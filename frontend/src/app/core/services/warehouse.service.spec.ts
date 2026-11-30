import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { WarehouseService } from './warehouse.service';
import { ApiService } from './api';
import { ok, pagedOk, statusStats, warehouse } from '../../../testing/fixtures';
import { mockApiService } from '../../../testing/mocks';

describe('WarehouseService', () => {
  let service: WarehouseService;
  let api: ReturnType<typeof mockApiService>;

  beforeEach(() => {
    api = mockApiService();
    TestBed.configureTestingModule({
      providers: [WarehouseService, { provide: ApiService, useValue: api }],
    });
    service = TestBed.inject(WarehouseService);
  });

  it('getAll usa página, tamaño, orden y dirección por defecto', () => {
    api.get.mockReturnValue(of(pagedOk([warehouse()])));

    service.getAll().subscribe();

    expect(api.get).toHaveBeenCalledWith(
      '/warehouses?page=1&size=10&sortBy=createdAt&direction=DESC',
    );
  });

  it('getAll agrega isActive y respeta el orden solicitado', () => {
    api.get.mockReturnValue(of(pagedOk([warehouse()])));

    service.getAll(2, 5, false, 'code', 'asc').subscribe();

    expect(api.get).toHaveBeenCalledWith(
      '/warehouses?page=2&size=5&sortBy=code&direction=ASC&isActive=false',
    );
  });

  it('getAll omite isActive cuando el filtro es null', () => {
    api.get.mockReturnValue(of(pagedOk([])));

    service.getAll(1, 10, null).subscribe();

    const [url] = api.get.mock.calls[0] as [string];
    expect(url).not.toContain('isActive');
  });

  it('getStats consulta el conteo por estado', () => {
    api.get.mockReturnValue(of(ok(statusStats())));

    service.getStats().subscribe();

    expect(api.get).toHaveBeenCalledWith('/warehouses/stats');
  });

  it('getById consulta el detalle por id', () => {
    api.get.mockReturnValue(of(ok(warehouse())));

    service.getById('wh-1').subscribe();

    expect(api.get).toHaveBeenCalledWith('/warehouses/wh-1');
  });

  it('create hace POST del request', () => {
    const request = {
      name: 'Bodega principal',
      code: 'BOD-01',
      location: 'Sede norte',
      description: 'Almacenamiento principal',
    };
    api.post.mockReturnValue(of(ok(warehouse())));

    service.create(request).subscribe();

    expect(api.post).toHaveBeenCalledWith('/warehouses', request);
  });

  it('update hace PATCH del request parcial', () => {
    const request = { description: 'Nueva sede' };
    api.patch.mockReturnValue(of(ok(warehouse())));

    service.update('wh-1', request).subscribe();

    expect(api.patch).toHaveBeenCalledWith('/warehouses/wh-1', request);
  });

  it('delete hace DELETE por id', () => {
    api.delete.mockReturnValue(of(void 0));

    service.delete('wh-1').subscribe();

    expect(api.delete).toHaveBeenCalledWith('/warehouses/wh-1');
  });
});

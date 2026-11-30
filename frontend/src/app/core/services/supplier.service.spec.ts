import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { SupplierService } from './supplier.service';
import { ApiService } from './api';
import { ok, pagedOk, statusStats, supplier } from '../../../testing/fixtures';
import { mockApiService } from '../../../testing/mocks';

describe('SupplierService', () => {
  let service: SupplierService;
  let api: ReturnType<typeof mockApiService>;

  beforeEach(() => {
    api = mockApiService();
    TestBed.configureTestingModule({
      providers: [SupplierService, { provide: ApiService, useValue: api }],
    });
    service = TestBed.inject(SupplierService);
  });

  it('getAll usa página, tamaño, orden y dirección por defecto', () => {
    api.get.mockReturnValue(of(pagedOk([supplier()])));

    service.getAll().subscribe();

    expect(api.get).toHaveBeenCalledWith(
      '/suppliers?page=1&size=10&sortBy=createdAt&direction=DESC',
    );
  });

  it('getAll agrega isActive y respeta el orden solicitado', () => {
    api.get.mockReturnValue(of(pagedOk([supplier()])));

    service.getAll(3, 15, true, 'name', 'asc').subscribe();

    expect(api.get).toHaveBeenCalledWith(
      '/suppliers?page=3&size=15&sortBy=name&direction=ASC&isActive=true',
    );
  });

  it('getAll omite isActive cuando el filtro es undefined', () => {
    api.get.mockReturnValue(of(pagedOk([])));

    service.getAll(1, 10, undefined).subscribe();

    const [url] = api.get.mock.calls[0] as [string];
    expect(url).not.toContain('isActive');
  });

  it('getStats consulta el conteo por estado', () => {
    api.get.mockReturnValue(of(ok(statusStats())));

    service.getStats().subscribe();

    expect(api.get).toHaveBeenCalledWith('/suppliers/stats');
  });

  it('getById consulta el detalle por id', () => {
    api.get.mockReturnValue(of(ok(supplier())));

    service.getById('sup-1').subscribe();

    expect(api.get).toHaveBeenCalledWith('/suppliers/sup-1');
  });

  it('create hace POST del request', () => {
    const request = {
      name: 'Distribuidora Andina',
      nit: '900123456-7',
      contactName: 'Ana Pérez',
      email: 'compras@andina.com',
      phone: '3001234567',
      address: 'Calle 100 #20-30',
    };
    api.post.mockReturnValue(of(ok(supplier())));

    service.create(request).subscribe();

    expect(api.post).toHaveBeenCalledWith('/suppliers', request);
  });

  it('update hace PATCH del request parcial', () => {
    const request = { phone: '3009999999' };
    api.patch.mockReturnValue(of(ok(supplier())));

    service.update('sup-1', request).subscribe();

    expect(api.patch).toHaveBeenCalledWith('/suppliers/sup-1', request);
  });

  it('delete hace DELETE por id', () => {
    api.delete.mockReturnValue(of(void 0));

    service.delete('sup-1').subscribe();

    expect(api.delete).toHaveBeenCalledWith('/suppliers/sup-1');
  });
});

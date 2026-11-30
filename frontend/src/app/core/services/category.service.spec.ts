import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { CategoryService } from './category.service';
import { ApiService } from './api';
import { category, categoryDetail, ok, pagedOk, statusStats } from '../../../testing/fixtures';
import { mockApiService } from '../../../testing/mocks';

describe('CategoryService', () => {
  let service: CategoryService;
  let api: ReturnType<typeof mockApiService>;

  beforeEach(() => {
    api = mockApiService();
    TestBed.configureTestingModule({
      providers: [CategoryService, { provide: ApiService, useValue: api }],
    });
    service = TestBed.inject(CategoryService);
  });

  it('getAll usa página, tamaño, orden y dirección por defecto', () => {
    api.get.mockReturnValue(of(pagedOk([category()])));

    service.getAll().subscribe();

    expect(api.get).toHaveBeenCalledWith(
      '/categories?page=1&size=10&sortBy=createdAt&direction=DESC',
    );
  });

  it('getAll agrega isActive y respeta el orden solicitado', () => {
    api.get.mockReturnValue(of(pagedOk([category()])));

    service.getAll(2, 25, true, 'name', 'asc').subscribe();
    expect(api.get).toHaveBeenCalledWith(
      '/categories?page=2&size=25&sortBy=name&direction=ASC&isActive=true',
    );

    service.getAll(1, 10, false).subscribe();
    expect(api.get).toHaveBeenLastCalledWith(
      '/categories?page=1&size=10&sortBy=createdAt&direction=DESC&isActive=false',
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

    expect(api.get).toHaveBeenCalledWith('/categories/stats');
  });

  it('getById consulta el detalle por id', () => {
    api.get.mockReturnValue(of(ok(categoryDetail())));

    service.getById('cat-1').subscribe();

    expect(api.get).toHaveBeenCalledWith('/categories/cat-1');
  });

  it('create hace POST del request', () => {
    const request = { name: 'Electrónica', description: 'Equipos' };
    api.post.mockReturnValue(of(ok(category())));

    service.create(request).subscribe();

    expect(api.post).toHaveBeenCalledWith('/categories', request);
  });

  it('update hace PATCH del request parcial', () => {
    const request = { description: 'Nueva descripción' };
    api.patch.mockReturnValue(of(ok(category())));

    service.update('cat-1', request).subscribe();

    expect(api.patch).toHaveBeenCalledWith('/categories/cat-1', request);
  });

  it('delete hace DELETE por id', () => {
    api.delete.mockReturnValue(of(void 0));

    service.delete('cat-1').subscribe();

    expect(api.delete).toHaveBeenCalledWith('/categories/cat-1');
  });
});

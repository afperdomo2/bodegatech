import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { ProductService } from './product.service';
import { ApiService } from './api';
import { ok, pagedOk, product, productDetail, productStats } from '../../../testing/fixtures';
import { mockApiService } from '../../../testing/mocks';

describe('ProductService', () => {
  let service: ProductService;
  let api: ReturnType<typeof mockApiService>;

  beforeEach(() => {
    api = mockApiService();
    TestBed.configureTestingModule({
      providers: [ProductService, { provide: ApiService, useValue: api }],
    });
    service = TestBed.inject(ProductService);
  });

  it('getAll usa paginación, orden y filtro por defecto', () => {
    api.get.mockReturnValue(of(pagedOk([product()])));

    service.getAll().subscribe();

    expect(api.get).toHaveBeenCalledWith(
      '/products?page=1&size=10&sortBy=createdAt&direction=DESC',
    );
  });

  it('getAll agrega isActive cuando hay filtro de estado', () => {
    api.get.mockReturnValue(of(pagedOk([product()])));

    service.getAll(2, 5, true, 'name', 'asc').subscribe();
    expect(api.get).toHaveBeenCalledWith(
      '/products?page=2&size=5&sortBy=name&direction=ASC&isActive=true',
    );

    service.getAll(1, 10, false).subscribe();
    expect(api.get).toHaveBeenLastCalledWith(
      '/products?page=1&size=10&sortBy=createdAt&direction=DESC&isActive=false',
    );
  });

  it('getAll omite isActive cuando el filtro es null', () => {
    api.get.mockReturnValue(of(pagedOk([])));

    service.getAll(1, 10, null).subscribe();

    const [url] = api.get.mock.calls[0] as [string];
    expect(url).not.toContain('isActive');
  });

  it('getStats consulta el endpoint de estadísticas', () => {
    api.get.mockReturnValue(of(ok(productStats())));

    service.getStats().subscribe();

    expect(api.get).toHaveBeenCalledWith('/products/stats');
  });

  it('getById consulta el detalle por id', () => {
    api.get.mockReturnValue(of(ok(productDetail())));

    service.getById('prod-1').subscribe();

    expect(api.get).toHaveBeenCalledWith('/products/prod-1');
  });

  it('create hace POST del request', () => {
    const request = { name: 'Laptop', salePrice: 100, categoryId: 'cat-1', unitId: 'unit-1' };
    api.post.mockReturnValue(of(ok(product())));

    service.create(request).subscribe();

    expect(api.post).toHaveBeenCalledWith('/products', request);
  });

  it('update hace PATCH del request', () => {
    const request = { salePrice: 200 };
    api.patch.mockReturnValue(of(ok(product())));

    service.update('prod-1', request).subscribe();

    expect(api.patch).toHaveBeenCalledWith('/products/prod-1', request);
  });

  it('delete hace DELETE por id', () => {
    api.delete.mockReturnValue(of(void 0));

    service.delete('prod-1').subscribe();

    expect(api.delete).toHaveBeenCalledWith('/products/prod-1');
  });
});

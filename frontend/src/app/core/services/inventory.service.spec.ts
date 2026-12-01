import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { InventoryService } from './inventory.service';
import { ApiService } from './api';
import {
  inventory,
  inventoryStats,
  inventorySummary,
  ok,
  pagedOk,
} from '../../../testing/fixtures';
import { mockApiService } from '../../../testing/mocks';

describe('InventoryService', () => {
  let service: InventoryService;
  let api: ReturnType<typeof mockApiService>;

  beforeEach(() => {
    api = mockApiService();
    TestBed.configureTestingModule({
      providers: [InventoryService, { provide: ApiService, useValue: api }],
    });
    service = TestBed.inject(InventoryService);
  });

  it('getAll usa página, tamaño, orden y dirección por defecto', () => {
    api.get.mockReturnValue(of(pagedOk([inventorySummary()])));

    service.getAll().subscribe();

    expect(api.get).toHaveBeenCalledWith(
      '/inventories?page=1&size=10&sortBy=createdAt&direction=DESC',
    );
  });

  it('getAll agrega warehouseId, productId y lowStock cuando se informan', () => {
    api.get.mockReturnValue(of(pagedOk([inventorySummary()])));

    service.getAll(2, 20, 'wh-1', 'prod-1', true, 'quantity', 'asc').subscribe();

    expect(api.get).toHaveBeenCalledWith(
      '/inventories?page=2&size=20&sortBy=quantity&direction=ASC' +
        '&warehouseId=wh-1&productId=prod-1&lowStock=true',
    );
  });

  it('getAll omite lowStock cuando el valor no es true', () => {
    api.get.mockReturnValue(of(pagedOk([])));

    service.getAll(1, 10, undefined, undefined, false).subscribe();

    const [url] = api.get.mock.calls[0] as [string];
    expect(url).not.toContain('lowStock');
  });

  it('getStats consulta el conteo global sin query params', () => {
    api.get.mockReturnValue(of(ok(inventoryStats())));

    service.getStats().subscribe();

    expect(api.get).toHaveBeenCalledWith('/inventories/stats');
  });

  it('getStats agrega warehouseId cuando se informa', () => {
    api.get.mockReturnValue(of(ok(inventoryStats())));

    service.getStats('wh-1').subscribe();

    expect(api.get).toHaveBeenCalledWith('/inventories/stats?warehouseId=wh-1');
  });

  it('getById consulta el detalle por id', () => {
    api.get.mockReturnValue(of(ok(inventory())));

    service.getById('inv-1').subscribe();

    expect(api.get).toHaveBeenCalledWith('/inventories/inv-1');
  });
});

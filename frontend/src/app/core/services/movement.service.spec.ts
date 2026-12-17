import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { MovementService } from './movement.service';
import { ApiService } from './api';
import { movement, movementSummary, ok, pagedOk } from '../../../testing/fixtures';
import { mockApiService } from '../../../testing/mocks';
import { MovementType } from '../constants/movement-type.constants';

describe('MovementService', () => {
  let service: MovementService;
  let api: ReturnType<typeof mockApiService>;

  beforeEach(() => {
    api = mockApiService();
    TestBed.configureTestingModule({
      providers: [MovementService, { provide: ApiService, useValue: api }],
    });
    service = TestBed.inject(MovementService);
  });

  it('getAll usa página, tamaño, orden y dirección por defecto', () => {
    api.get.mockReturnValue(of(pagedOk([movementSummary()])));

    service.getAll().subscribe();

    expect(api.get).toHaveBeenCalledWith(
      '/movements?page=1&size=10&sortBy=createdAt&direction=DESC',
    );
  });

  it('getAll respeta la paginación y el orden solicitados', () => {
    api.get.mockReturnValue(of(pagedOk([movementSummary()])));

    service.getAll(4, 50, 'type', 'asc').subscribe();

    expect(api.get).toHaveBeenCalledWith('/movements?page=4&size=50&sortBy=type&direction=ASC');
  });

  it('create hace POST del movimiento con su tipo y detalles', () => {
    const request = {
      type: MovementType.PURCHASE_ENTRY,
      warehouseId: 'wh-1',
      supplierId: 'sup-1',
      referenceDocument: 'FAC-001',
      details: [{ productId: 'prod-1', quantity: 5 }],
    };
    api.post.mockReturnValue(of(ok(movement())));

    service.create(request).subscribe();

    expect(api.post).toHaveBeenCalledWith('/movements', request, undefined);
  });

  it('create envía la clave de idempotencia cuando se indica', () => {
    const request = {
      type: MovementType.PURCHASE_ENTRY,
      warehouseId: 'wh-1',
      details: [{ productId: 'prod-1', quantity: 5 }],
    };
    api.post.mockReturnValue(of(ok(movement())));

    service.create(request, 'clave-1').subscribe();

    expect(api.post).toHaveBeenCalledWith('/movements', request, {
      'Idempotency-Key': 'clave-1',
    });
  });

  it('getById consulta el detalle del movimiento', () => {
    api.get.mockReturnValue(of(ok(movement())));

    service.getById('mov-1').subscribe();

    expect(api.get).toHaveBeenCalledWith('/movements/mov-1');
  });
});

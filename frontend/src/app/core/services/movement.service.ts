import { Injectable, inject } from '@angular/core';
import { ApiService } from './api';
import type { CreateMovementRequest } from '../models/requests/movement.requests';
import type {
  InventoryMovementDto,
  InventoryMovementSummaryDto,
} from '../models/responses/movement.responses';
import type { ApiResponse, PagedResponse } from '../models/api.models';
import type { SortDirection } from '../utils/query-params.utils';

@Injectable({
  providedIn: 'root',
})
export class MovementService {
  private api = inject(ApiService);

  create(request: CreateMovementRequest, idempotencyKey?: string) {
    return this.api.post<ApiResponse<InventoryMovementDto>>(
      '/movements',
      request,
      idempotencyKey ? { 'Idempotency-Key': idempotencyKey } : undefined,
    );
  }

  getAll(
    page = 1,
    size = 10,
    sortBy = 'createdAt',
    direction: SortDirection = 'desc',
    search = '',
  ) {
    let url = `/movements?page=${page}&size=${size}&sortBy=${sortBy}&direction=${direction.toUpperCase()}`;
    if (search) url += `&q=${encodeURIComponent(search)}`;
    return this.api.get<ApiResponse<PagedResponse<InventoryMovementSummaryDto>>>(url);
  }

  getById(id: string) {
    return this.api.get<ApiResponse<InventoryMovementDto>>(`/movements/${id}`);
  }
}

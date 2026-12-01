import { Injectable, inject } from '@angular/core';
import { ApiService } from './api';
import type {
  InventoryDto,
  InventorySummaryDto,
  InventoryStatsDto,
} from '../models/responses/inventory.responses';
import type { ApiResponse, PagedResponse } from '../models/api.models';
import type { SortDirection } from '../utils/query-params.utils';

@Injectable({ providedIn: 'root' })
export class InventoryService {
  private api = inject(ApiService);

  getAll(
    page = 1,
    size = 10,
    warehouseId?: string,
    productId?: string,
    lowStock?: boolean,
    sortBy = 'createdAt',
    direction: SortDirection = 'desc',
    search = '',
  ) {
    let url = `/inventories?page=${page}&size=${size}&sortBy=${sortBy}&direction=${direction.toUpperCase()}`;
    if (warehouseId) url += `&warehouseId=${warehouseId}`;
    if (productId) url += `&productId=${productId}`;
    if (lowStock === true) url += `&lowStock=true`;
    if (search) url += `&q=${encodeURIComponent(search)}`;
    return this.api.get<ApiResponse<PagedResponse<InventorySummaryDto>>>(url);
  }

  /**
   * Conteo de registros de inventario (total y stock bajo), opcionalmente por bodega.
   * GET /api/inventories/stats
   */
  getStats(warehouseId?: string) {
    let url = '/inventories/stats';
    if (warehouseId) url += `?warehouseId=${warehouseId}`;
    return this.api.get<ApiResponse<InventoryStatsDto>>(url);
  }

  getById(id: string) {
    return this.api.get<ApiResponse<InventoryDto>>(`/inventories/${id}`);
  }
}

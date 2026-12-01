import { Injectable, inject } from '@angular/core';
import { ApiService } from './api';
import type {
  CreateSupplierRequest,
  UpdateSupplierRequest,
} from '../models/requests/supplier.requests';
import type { SupplierDto, SupplierDetail } from '../models/responses/supplier.responses';
import type { ApiResponse, PagedResponse, StatusStatsDto } from '../models/api.models';
import type { SortDirection } from '../utils/query-params.utils';

@Injectable({
  providedIn: 'root',
})
export class SupplierService {
  private api = inject(ApiService);

  getAll(
    page = 1,
    size = 10,
    isActive?: boolean | null,
    sortBy = 'createdAt',
    direction: SortDirection = 'desc',
  ) {
    let url = `/suppliers?page=${page}&size=${size}&sortBy=${sortBy}&direction=${direction.toUpperCase()}`;
    if (isActive !== null && isActive !== undefined) url += `&isActive=${isActive}`;
    return this.api.get<ApiResponse<PagedResponse<SupplierDto>>>(url);
  }

  /**
   * Conteo de proveedores por estado.
   * GET /api/suppliers/stats
   */
  getStats() {
    return this.api.get<ApiResponse<StatusStatsDto>>('/suppliers/stats');
  }

  getById(id: string) {
    return this.api.get<ApiResponse<SupplierDetail>>(`/suppliers/${id}`);
  }

  create(request: CreateSupplierRequest) {
    return this.api.post<ApiResponse<SupplierDto>>(`/suppliers`, request);
  }

  update(id: string, request: UpdateSupplierRequest) {
    return this.api.patch<ApiResponse<SupplierDto>>(`/suppliers/${id}`, request);
  }

  delete(id: string) {
    return this.api.delete<void>(`/suppliers/${id}`);
  }
}

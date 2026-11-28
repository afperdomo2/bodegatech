import { Injectable, inject } from '@angular/core';
import { ApiService } from './api';
import type {
  CreateCategoryRequest,
  UpdateCategoryRequest,
} from '../models/requests/category.requests';
import type {
  CategoryDto,
  CategorySummaryDto,
  CategoryDetail,
} from '../models/responses/category.responses';
import type { ApiResponse, PagedResponse, StatusStatsDto } from '../models/api.models';
import type { SortDirection } from '../utils/query-params.utils';

/**
 * Servicio HTTP puro para categorías.
 * Solo maneja comunicación con la API — sin estado, sin signals.
 * 
 * Los métodos retornan Observables tipados que otros servicios (StateService)
 * pueden consumir y transformar en estado reactivo.
 */
@Injectable({
  providedIn: 'root',
})
export class CategoryService {
  private api = inject(ApiService);

  /**
   * Obtener lista paginada de categorías (listado ligero).
   * GET /api/categories?page={page}&size={size}&sortBy=createdAt&direction=DESC[&isActive=true/false]
   * Retorna: PagedResponse<CategorySummaryDto>
   * 
   * @param page página (default 1)
   * @param size tamaño de página (default 10)
   * @param isActive filtro opcional: true=activos, false=inactivos, null/undefined=todos
   */
  getAll(
    page = 1,
    size = 10,
    isActive?: boolean | null,
    sortBy = 'createdAt',
    direction: SortDirection = 'desc',
  ) {
    let url = `/categories?page=${page}&size=${size}&sortBy=${sortBy}&direction=${direction.toUpperCase()}`;
    if (isActive !== null && isActive !== undefined) {
      url += `&isActive=${isActive}`;
    }
    return this.api.get<ApiResponse<PagedResponse<CategorySummaryDto>>>(url);
  }

  /**
   * Conteo de categorías por estado.
   * GET /api/categories/stats
   */
  getStats() {
    return this.api.get<ApiResponse<StatusStatsDto>>('/categories/stats');
  }

  /**
   * Obtener una categoría por ID (detalle completo).
   * GET /api/categories/{id}
   * Retorna: CategoryDetail (con version, timestamps)
   */
  getById(id: string) {
    return this.api.get<ApiResponse<CategoryDetail>>(`/categories/${id}`);
  }

  /**
   * Crear una nueva categoría.
   * POST /api/categories
   * Entrada: CreateCategoryRequest
   * Retorna: CategoryDto (básico, sin version/timestamps)
   * HTTP: 201 Created en éxito
   */
  create(request: CreateCategoryRequest) {
    return this.api.post<ApiResponse<CategoryDto>>(`/categories`, request);
  }

  /**
   * Actualizar parcialmente una categoría.
   * PATCH /api/categories/{id}
   * Entrada: UpdateCategoryRequest (campos opcionales)
   * Retorna: CategoryDto (básico, sin version/timestamps)
   * Solo los campos enviados en el request se actualizan
   */
  update(id: string, request: UpdateCategoryRequest) {
    return this.api.patch<ApiResponse<CategoryDto>>(`/categories/${id}`, request);
  }

  /**
   * Eliminar (soft-delete) una categoría.
   * DELETE /api/categories/{id}
   * HTTP: 204 No Content en éxito
   * HTTP: 409 Conflict si la categoría tiene productos asignados
   */
  delete(id: string) {
    return this.api.delete<void>(`/categories/${id}`);
  }
}

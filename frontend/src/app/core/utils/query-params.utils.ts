import type { ActivatedRoute, Params, Router } from '@angular/router';

export type StatusFilter = 'all' | 'active' | 'inactive';
export type ProductSortField = 'createdAt' | 'name' | 'salePrice';
export type SortDirection = 'asc' | 'desc';

const PRODUCT_SORT_FIELDS: ProductSortField[] = ['createdAt', 'name', 'salePrice'];

/** Normaliza el parámetro `page` a un entero >= 1 (base 1). */
export function parsePage(value: string | null): number {
  const page = Number(value);
  return Number.isInteger(page) && page > 0 ? page : 1;
}

/** Normaliza el parámetro `status`; cualquier valor desconocido cae en `all`. */
export function parseStatus(value: string | null): StatusFilter {
  return value === 'active' || value === 'inactive' ? value : 'all';
}

/** Normaliza el parámetro `sort`; campos desconocidos caen en `createdAt`. */
export function parseSortField(value: string | null): ProductSortField {
  return PRODUCT_SORT_FIELDS.includes(value as ProductSortField)
    ? (value as ProductSortField)
    : 'createdAt';
}

/** Normaliza el parámetro `dir`; el default es descendente. */
export function parseSortDirection(value: string | null): SortDirection {
  return value === 'asc' ? 'asc' : 'desc';
}

/** Traduce el filtro de UI al parámetro `isActive` de la API. */
export function statusToIsActive(status: StatusFilter): boolean | null {
  if (status === 'active') {
    return true;
  }
  if (status === 'inactive') {
    return false;
  }
  return null;
}

/**
 * Actualiza los query params de la ruta actual preservando el resto.
 * Usa `replaceUrl` para que los cambios de tabla no ensucien el historial.
 */
export function updateTableQueryParams(
  router: Router,
  route: ActivatedRoute,
  params: Params,
): void {
  void router.navigate([], {
    relativeTo: route,
    queryParams: params,
    queryParamsHandling: 'merge',
    replaceUrl: true,
  });
}

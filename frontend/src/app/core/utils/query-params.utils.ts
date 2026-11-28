import type { ActivatedRoute, Params, Router } from '@angular/router';

export type StatusFilter = 'all' | 'active' | 'inactive';
export type SortDirection = 'asc' | 'desc';

/** Normaliza el parámetro `page` a un entero >= 1 (base 1). */
export function parsePage(value: string | null): number {
  const page = Number(value);
  return Number.isInteger(page) && page > 0 ? page : 1;
}

/** Normaliza el parámetro `status`; cualquier valor desconocido cae en `all`. */
export function parseStatus(value: string | null): StatusFilter {
  return value === 'active' || value === 'inactive' ? value : 'all';
}

/** Normaliza el parámetro `sort` contra los campos permitidos del listado. */
export function parseSortField<T extends string>(
  value: string | null,
  allowed: readonly T[],
  fallback: T,
): T {
  return allowed.includes(value as T) ? (value as T) : fallback;
}

/** Normaliza el parámetro `dir`; el default es descendente. */
export function parseSortDirection(value: string | null): SortDirection {
  return value === 'asc' ? 'asc' : 'desc';
}

/** Interpreta un query param booleano (`true`/`1`). */
export function parseBooleanParam(value: string | null): boolean {
  return value === 'true' || value === '1';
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

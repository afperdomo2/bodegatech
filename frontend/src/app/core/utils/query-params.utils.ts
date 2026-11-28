import type { ActivatedRoute, Params, Router } from '@angular/router';

export type StatusFilter = 'all' | 'active' | 'inactive';

/** Normaliza el parámetro `page` a un entero >= 1 (base 1). */
export function parsePage(value: string | null): number {
  const page = Number(value);
  return Number.isInteger(page) && page > 0 ? page : 1;
}

/** Normaliza el parámetro `status`; cualquier valor desconocido cae en `all`. */
export function parseStatus(value: string | null): StatusFilter {
  return value === 'active' || value === 'inactive' ? value : 'all';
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

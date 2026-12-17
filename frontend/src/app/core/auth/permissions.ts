import type { UserRole } from '../models/auth.models';

/**
 * Acciones que la UI puede habilitar u ocultar según el rol.
 *
 * Es un espejo de la matriz del backend; el backend sigue siendo la fuente
 * de verdad y rechaza con 403 cualquier acción no permitida.
 */
export type Permission =
  | 'products:write'
  | 'products:delete'
  | 'images:write'
  | 'categories:write'
  | 'units:write'
  | 'warehouses:write'
  | 'suppliers:write'
  | 'suppliers:delete'
  | 'movements:register'
  | 'movements:adjust'
  | 'reports:read'
  | 'costs:read'
  | 'users:manage';

const ADMIN_PERMISSIONS: readonly Permission[] = [
  'products:write',
  'products:delete',
  'images:write',
  'categories:write',
  'units:write',
  'warehouses:write',
  'suppliers:write',
  'suppliers:delete',
  'movements:register',
  'movements:adjust',
  'reports:read',
  'costs:read',
  'users:manage',
];

const SUPERVISOR_PERMISSIONS: readonly Permission[] = [
  'products:write',
  'images:write',
  'suppliers:write',
  'movements:register',
  'movements:adjust',
  'reports:read',
  'costs:read',
];

const OPERADOR_PERMISSIONS: readonly Permission[] = ['movements:register'];

const CONSULTOR_PERMISSIONS: readonly Permission[] = ['reports:read', 'costs:read'];

/** Permisos efectivos por rol. */
export const ROLE_PERMISSIONS: Record<UserRole, readonly Permission[]> = {
  ADMIN: ADMIN_PERMISSIONS,
  SUPERVISOR: SUPERVISOR_PERMISSIONS,
  OPERADOR: OPERADOR_PERMISSIONS,
  CONSULTOR: CONSULTOR_PERMISSIONS,
};

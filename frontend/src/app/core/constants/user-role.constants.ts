import type { UserRole } from '../models/auth.models';

export interface UserRoleOption {
  value: UserRole;
  label: string;
  description: string;
}

export const USER_ROLE_OPTIONS: UserRoleOption[] = [
  {
    value: 'ADMIN',
    label: 'Administrador',
    description: 'Acceso total y gestión de usuarios.',
  },
  {
    value: 'OPERADOR',
    label: 'Operador',
    description: 'Operación diaria del inventario.',
  },
];

export function getUserRoleLabel(role: UserRole): string {
  return USER_ROLE_OPTIONS.find((option) => option.value === role)?.label ?? role;
}

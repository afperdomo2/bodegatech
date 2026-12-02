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
    value: 'SUPERVISOR',
    label: 'Supervisor',
    description: 'Operación, catálogo y reportes. No gestiona usuarios.',
  },
  {
    value: 'OPERADOR',
    label: 'Bodeguero / Operador',
    description: 'Inventario y movimientos. Sin costos, ajustes ni reportes.',
  },
  {
    value: 'CONSULTOR',
    label: 'Consulta / Auditoría',
    description: 'Solo lectura, incluidos costos y reportes.',
  },
];

export function getUserRoleLabel(role: UserRole): string {
  return USER_ROLE_OPTIONS.find((option) => option.value === role)?.label ?? role;
}

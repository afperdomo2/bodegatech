import type { Routes } from '@angular/router';
import { roleGuard } from '../../../core/auth/role.guard';

export const MOVEMENTS_REGISTER_ROUTES: Routes = [
  {
    path: '',
    canActivate: [roleGuard],
    data: { roles: ['ADMIN', 'SUPERVISOR', 'OPERADOR'] },
    loadComponent: () =>
      import('./pages/movement-register/movement-register').then(
        (m) => m.MovementRegisterComponent,
      ),
  },
];

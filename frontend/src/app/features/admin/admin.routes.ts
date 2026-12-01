import type { Routes } from '@angular/router';
import { roleGuard } from '../../core/auth/role.guard';
import { UsersComponent } from './users/pages/users/users';

export const ADMIN_ROUTES: Routes = [
  {
    path: '',
    component: UsersComponent,
    canActivate: [roleGuard],
    data: { roles: ['ADMIN'] },
  },
];

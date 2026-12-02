import type { Routes } from '@angular/router';
import { roleGuard } from '../../core/auth/role.guard';
import { ReportsComponent } from './pages/reports/reports';

export const REPORTS_ROUTES: Routes = [
  {
    path: '',
    component: ReportsComponent,
    canActivate: [roleGuard],
    data: { roles: ['ADMIN', 'SUPERVISOR', 'CONSULTOR'] },
  },
];

import { DashboardComponent } from './pages/dashboard/dashboard';
import { DASHBOARD_ROUTES } from './dashboard.routes';

describe('DASHBOARD_ROUTES', () => {
  it('monta el dashboard en la ruta raíz del módulo', () => {
    expect(DASHBOARD_ROUTES).toHaveLength(1);
    expect(DASHBOARD_ROUTES[0].path).toBe('');
    expect(DASHBOARD_ROUTES[0].component).toBe(DashboardComponent);
  });
});

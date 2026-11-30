import { ReportsComponent } from './pages/reports/reports';
import { REPORTS_ROUTES } from './reports.routes';

describe('REPORTS_ROUTES', () => {
  it('monta los reportes en la ruta raíz del módulo', () => {
    expect(REPORTS_ROUTES).toHaveLength(1);
    expect(REPORTS_ROUTES[0].path).toBe('');
    expect(REPORTS_ROUTES[0].component).toBe(ReportsComponent);
  });
});

import { AdminComponent } from './pages/admin/admin';
import { ADMIN_ROUTES } from './admin.routes';

describe('ADMIN_ROUTES', () => {
  it('monta la administración en la ruta raíz del módulo', () => {
    expect(ADMIN_ROUTES).toHaveLength(1);
    expect(ADMIN_ROUTES[0].path).toBe('');
    expect(ADMIN_ROUTES[0].component).toBe(AdminComponent);
  });
});

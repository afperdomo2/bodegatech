import { LoginComponent } from './pages/login/login';
import { authRoutes } from './auth.routes';

describe('authRoutes', () => {
  it('monta el login en la ruta raíz del módulo', () => {
    expect(authRoutes).toHaveLength(1);
    expect(authRoutes[0].path).toBe('');
    expect(authRoutes[0].component).toBe(LoginComponent);
  });
});

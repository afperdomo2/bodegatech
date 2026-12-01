import { authRoutes } from './auth.routes';

describe('authRoutes', () => {
  it('monta login y registro como rutas de primer nivel', () => {
    expect(authRoutes).toHaveLength(2);
    expect(authRoutes.map((route) => route.path)).toEqual(['login', 'register']);
  });

  it('ambas rutas cargan el componente de forma perezosa y usan guestGuard', () => {
    for (const route of authRoutes) {
      expect(typeof route.loadComponent).toBe('function');
      expect(route.canActivate?.length).toBe(1);
    }
  });
});

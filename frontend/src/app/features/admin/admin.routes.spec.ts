import { roleGuard } from '../../core/auth/role.guard';
import { ADMIN_ROUTES } from './admin.routes';
import { UsersComponent } from './users/pages/users/users';

describe('ADMIN_ROUTES', () => {
  it('monta la gestión de usuarios con el guard de ADMIN', () => {
    expect(ADMIN_ROUTES).toHaveLength(1);
    expect(ADMIN_ROUTES[0].path).toBe('');
    expect(ADMIN_ROUTES[0].component).toBe(UsersComponent);
    expect(ADMIN_ROUTES[0].canActivate).toEqual([roleGuard]);
    expect(ADMIN_ROUTES[0].data).toEqual({ roles: ['ADMIN'] });
  });
});

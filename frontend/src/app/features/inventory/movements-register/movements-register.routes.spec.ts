import { MOVEMENTS_REGISTER_ROUTES } from './movements-register.routes';

describe('MOVEMENTS_REGISTER_ROUTES', () => {
  it('monta el registro de movimientos con carga perezosa', async () => {
    expect(MOVEMENTS_REGISTER_ROUTES).toHaveLength(1);
    expect(MOVEMENTS_REGISTER_ROUTES[0].path).toBe('');
    expect(typeof MOVEMENTS_REGISTER_ROUTES[0].loadComponent).toBe('function');

    const component = await MOVEMENTS_REGISTER_ROUTES[0].loadComponent?.();
    expect(component).toBeDefined();
  });

  it('restringe el registro a ADMIN, SUPERVISOR y OPERADOR', () => {
    expect(MOVEMENTS_REGISTER_ROUTES[0].canActivate).toHaveLength(1);
    expect(MOVEMENTS_REGISTER_ROUTES[0].data?.['roles']).toEqual([
      'ADMIN',
      'SUPERVISOR',
      'OPERADOR',
    ]);
  });
});

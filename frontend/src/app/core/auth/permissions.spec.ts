import { ROLE_PERMISSIONS } from './permissions';

describe('ROLE_PERMISSIONS', () => {
  it('ADMIN tiene todos los permisos, incluida la gestión de usuarios y los borrados', () => {
    const permissions = ROLE_PERMISSIONS.ADMIN;

    expect(permissions).toContain('users:manage');
    expect(permissions).toContain('products:write');
    expect(permissions).toContain('products:delete');
    expect(permissions).toContain('categories:write');
    expect(permissions).toContain('movements:adjust');
    expect(permissions).toContain('reports:read');
    expect(permissions).toContain('costs:read');
  });

  it('SUPERVISOR escribe catálogo y opera, pero no gestiona usuarios ni datos maestros', () => {
    const permissions = ROLE_PERMISSIONS.SUPERVISOR;

    expect(permissions).toContain('products:write');
    expect(permissions).toContain('images:write');
    expect(permissions).toContain('suppliers:write');
    expect(permissions).toContain('movements:register');
    expect(permissions).toContain('movements:adjust');
    expect(permissions).toContain('reports:read');
    expect(permissions).toContain('costs:read');
    expect(permissions).not.toContain('products:delete');
    expect(permissions).not.toContain('suppliers:delete');
    expect(permissions).not.toContain('categories:write');
    expect(permissions).not.toContain('units:write');
    expect(permissions).not.toContain('warehouses:write');
    expect(permissions).not.toContain('users:manage');
  });

  it('OPERADOR solo registra movimientos', () => {
    expect(ROLE_PERMISSIONS.OPERADOR).toEqual(['movements:register']);
  });

  it('CONSULTOR solo lee reportes y costos', () => {
    expect(ROLE_PERMISSIONS.CONSULTOR).toEqual(['reports:read', 'costs:read']);
  });
});

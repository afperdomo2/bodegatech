import { TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { AuthService } from './auth.service';
import { ApiService } from '../services/api';
import { mockApiService } from '../../../testing/mocks';
import { ok } from '../../../testing/fixtures';
import type { AuthUser } from '../models/auth.models';

describe('AuthService', () => {
  let service: AuthService;
  let api: ReturnType<typeof mockApiService>;

  const user: AuthUser = {
    id: 'user-1',
    name: 'Ana Pérez',
    email: 'ana@example.com',
    roles: ['OPERADOR'],
    isActive: true,
  };

  beforeEach(() => {
    api = mockApiService();
    TestBed.configureTestingModule({
      providers: [AuthService, { provide: ApiService, useValue: api }],
    });
    service = TestBed.inject(AuthService);
  });

  it('login hace POST, guarda el usuario y expone el rol', () => {
    const request = { email: 'ana@example.com', password: 'Secret123!', rememberMe: true };
    api.post.mockReturnValue(of(ok(user)));

    service.login(request).subscribe();

    expect(api.post).toHaveBeenCalledWith('/auth/login', request);
    expect(service.user()).toEqual(user);
    expect(service.isAuthenticated()).toBe(true);
    expect(service.roles()).toEqual(['OPERADOR']);
    expect(service.isAdmin()).toBe(false);
    expect(service.hasAnyRole(['ADMIN', 'OPERADOR'])).toBe(true);
    expect(service.hasAnyRole(['ADMIN'])).toBe(false);
  });

  it('register hace POST y no inicia sesión por sí solo', () => {
    const request = { name: 'Ana', email: 'ana@example.com', password: 'Secret123!' };
    api.post.mockReturnValue(of(ok(user)));

    service.register(request).subscribe();

    expect(api.post).toHaveBeenCalledWith('/auth/register', request);
    expect(service.user()).toBeNull();
  });

  it('restoreSession hidrata al usuario desde /auth/me', async () => {
    api.get.mockReturnValue(of(ok(user)));

    await service.restoreSession();

    expect(api.get).toHaveBeenCalledWith('/auth/me');
    expect(service.user()).toEqual(user);
  });

  it('restoreSession deja la sesión vacía si /auth/me falla', async () => {
    api.get.mockReturnValue(throwError(() => ({ status: 401, message: 'Sin sesión' })));

    await service.restoreSession();

    expect(service.user()).toBeNull();
    expect(service.isAuthenticated()).toBe(false);
  });

  it('logout hace POST y limpia el usuario al completar', () => {
    api.post.mockReturnValueOnce(of(ok(user)));
    service
      .login({ email: 'ana@example.com', password: 'Secret123!', rememberMe: false })
      .subscribe();
    api.post.mockReturnValueOnce(of(void 0));

    service.logout().subscribe();

    expect(api.post).toHaveBeenLastCalledWith('/auth/logout', {});
    expect(service.user()).toBeNull();
  });

  it('clearSession limpia el usuario sin llamar a la API', () => {
    api.post.mockReturnValue(of(ok(user)));
    service
      .login({ email: 'ana@example.com', password: 'Secret123!', rememberMe: false })
      .subscribe();

    service.clearSession();

    expect(service.user()).toBeNull();
    expect(service.isAuthenticated()).toBe(false);
  });
});

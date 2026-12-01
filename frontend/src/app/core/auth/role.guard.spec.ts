import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import type { ActivatedRouteSnapshot, RouterStateSnapshot, UrlTree } from '@angular/router';
import { roleGuard } from './role.guard';
import { AuthService } from './auth.service';
import type { UserRole } from '../models/auth.models';

describe('roleGuard', () => {
  let roles: UserRole[];
  let router: Router;

  beforeEach(() => {
    roles = [];
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        {
          provide: AuthService,
          useValue: {
            hasAnyRole: (required: readonly UserRole[]) =>
              required.some((role) => roles.includes(role)),
          },
        },
      ],
    });
    router = TestBed.inject(Router);
  });

  function run(required?: UserRole[]): boolean | UrlTree {
    const route = { data: required ? { roles: required } : {} } as ActivatedRouteSnapshot;
    return TestBed.runInInjectionContext(() => roleGuard(route, {} as RouterStateSnapshot)) as
      | boolean
      | UrlTree;
  }

  it('permite el acceso cuando el usuario tiene uno de los roles requeridos', () => {
    roles = ['ADMIN', 'OPERADOR'];

    expect(run(['ADMIN'])).toBe(true);
  });

  it('redirige al dashboard cuando no tiene ninguno de los roles', () => {
    roles = ['OPERADOR'];

    const result = run(['ADMIN']);

    expect(router.serializeUrl(result as UrlTree)).toBe('/dashboard');
  });

  it('permite el acceso si la ruta no declara roles', () => {
    roles = [];

    expect(run()).toBe(true);
  });
});

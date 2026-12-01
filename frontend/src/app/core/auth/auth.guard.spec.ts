import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { convertToParamMap, provideRouter, Router } from '@angular/router';
import type { ActivatedRouteSnapshot, RouterStateSnapshot, UrlTree } from '@angular/router';
import { authGuard, guestGuard, safeReturnUrl } from './auth.guard';
import { AuthService } from './auth.service';

describe('auth guards', () => {
  const authenticated = signal(false);
  let router: Router;

  beforeEach(() => {
    authenticated.set(false);
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        {
          provide: AuthService,
          useValue: { isAuthenticated: () => authenticated() },
        },
      ],
    });
    router = TestBed.inject(Router);
  });

  function runAuthGuard(): boolean | UrlTree {
    return TestBed.runInInjectionContext(() =>
      authGuard({} as ActivatedRouteSnapshot, { url: '/dashboard' } as RouterStateSnapshot),
    ) as boolean | UrlTree;
  }

  function runGuestGuard(returnUrl?: string): boolean | UrlTree {
    const route = {
      queryParamMap: convertToParamMap(returnUrl ? { returnUrl } : {}),
    } as ActivatedRouteSnapshot;
    return TestBed.runInInjectionContext(() => guestGuard(route, {} as RouterStateSnapshot)) as
      | boolean
      | UrlTree;
  }

  it('authGuard redirige al login con returnUrl cuando no hay sesión', () => {
    const result = runAuthGuard();

    expect(router.serializeUrl(result as UrlTree)).toBe('/login?returnUrl=%2Fdashboard');
  });

  it('authGuard permite el acceso cuando hay sesión', () => {
    authenticated.set(true);

    expect(runAuthGuard()).toBe(true);
  });

  it('guestGuard permite el login cuando no hay sesión', () => {
    expect(runGuestGuard()).toBe(true);
  });

  it('guestGuard redirige a una ruta interna segura cuando ya hay sesión', () => {
    authenticated.set(true);

    const result = runGuestGuard('/inventory');

    expect(router.serializeUrl(result as UrlTree)).toBe('/inventory');
  });

  it('guestGuard evita open redirects y cae en dashboard', () => {
    authenticated.set(true);

    const result = runGuestGuard('//evil.example.com');

    expect(router.serializeUrl(result as UrlTree)).toBe('/dashboard');
  });

  it('safeReturnUrl acepta solo rutas internas', () => {
    expect(safeReturnUrl('/inventory')).toBe('/inventory');
    expect(safeReturnUrl('https://evil.example.com')).toBe('/dashboard');
    expect(safeReturnUrl('//evil.example.com')).toBe('/dashboard');
    expect(safeReturnUrl(null)).toBe('/dashboard');
    expect(safeReturnUrl('', '/login')).toBe('/login');
  });
});

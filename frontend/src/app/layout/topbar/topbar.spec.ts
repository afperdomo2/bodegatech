import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { of, throwError } from 'rxjs';
import { AuthService } from '../../core/auth/auth.service';
import { ToastService } from '../../shared/services/toast.service';
import { TopbarComponent } from './topbar';

describe('TopbarComponent', () => {
  const user = signal({
    id: '1',
    name: 'Ana Pérez',
    email: 'ana@bodegatech.local',
    roles: ['ADMIN'] as const,
    isActive: true,
    lastLoginAt: null,
    createdAt: '2026-11-30T12:00:00',
  });

  let authMock: {
    user: ReturnType<typeof user.asReadonly>;
    logout: ReturnType<typeof vi.fn>;
    clearSession: ReturnType<typeof vi.fn>;
  };
  let toastMock: { success: ReturnType<typeof vi.fn>; error: ReturnType<typeof vi.fn> };
  let router: Router;

  beforeEach(async () => {
    authMock = {
      user: user.asReadonly(),
      logout: vi.fn(() => of(undefined)),
      clearSession: vi.fn(),
    };
    toastMock = { success: vi.fn(), error: vi.fn() };

    await TestBed.configureTestingModule({
      imports: [TopbarComponent],
      providers: [
        provideRouter([]),
        { provide: AuthService, useValue: authMock },
        { provide: ToastService, useValue: toastMock },
      ],
    }).compileComponents();

    router = TestBed.inject(Router);
    vi.spyOn(router, 'navigate').mockResolvedValue(true);
  });

  afterEach(() => {
    vi.restoreAllMocks();
  });

  it('muestra el nombre, email e inicial del usuario autenticado', () => {
    const fixture = TestBed.createComponent(TopbarComponent);
    fixture.detectChanges();

    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';

    expect(text).toContain('Ana Pérez');
    expect(text).toContain('ana@bodegatech.local');
    expect(text).toContain('A');
  });

  it('emite sidebarToggled al pulsar el botón de menú', () => {
    const fixture = TestBed.createComponent(TopbarComponent);
    fixture.detectChanges();
    const spy = vi.fn();
    fixture.componentInstance.sidebarToggled.subscribe(spy);

    const button = (fixture.nativeElement as HTMLElement).querySelector<HTMLButtonElement>(
      'button[aria-label="Toggle sidebar"]',
    );
    button?.click();

    expect(spy).toHaveBeenCalledTimes(1);
  });

  it('navega a mi perfil', () => {
    const fixture = TestBed.createComponent(TopbarComponent);

    fixture.componentInstance.onProfileSelected();

    expect(router.navigate).toHaveBeenCalledWith(['/profile']);
  });

  it('cierra sesión y navega al login', () => {
    const fixture = TestBed.createComponent(TopbarComponent);

    fixture.componentInstance.onLogoutSelected();

    expect(authMock.logout).toHaveBeenCalledTimes(1);
    expect(fixture.componentInstance.isLoggingOut()).toBe(false);
    expect(router.navigate).toHaveBeenCalledWith(['/login'], {
      queryParams: { reason: 'logout' },
    });
  });

  it('ante un 401 limpia la sesión y vuelve al login', () => {
    authMock.logout.mockReturnValue(throwError(() => ({ status: 401, message: 'Sin sesión' })));
    const fixture = TestBed.createComponent(TopbarComponent);

    fixture.componentInstance.onLogoutSelected();

    expect(authMock.clearSession).toHaveBeenCalledTimes(1);
    expect(router.navigate).toHaveBeenCalledWith(['/login'], {
      queryParams: { reason: 'logout' },
    });
  });

  it('ante un error de red avisa y permite reintentar', () => {
    authMock.logout.mockReturnValue(throwError(() => ({ status: 500, message: 'Error' })));
    const fixture = TestBed.createComponent(TopbarComponent);

    fixture.componentInstance.onLogoutSelected();

    expect(toastMock.error).toHaveBeenCalledWith('No se pudo cerrar sesión. Intenta de nuevo.');
    expect(fixture.componentInstance.isLoggingOut()).toBe(false);
    expect(router.navigate).not.toHaveBeenCalled();
  });
});

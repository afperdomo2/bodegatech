import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { of } from 'rxjs';
import { AuthService } from '../../core/auth/auth.service';
import { TopbarComponent } from './topbar';

describe('TopbarComponent', () => {
  const user = signal({
    id: '1',
    name: 'Ana Pérez',
    email: 'ana@bodegatech.local',
    roles: ['ADMIN'] as const,
    isActive: true,
  });

  let authMock: {
    user: ReturnType<typeof user.asReadonly>;
    logout: ReturnType<typeof vi.fn>;
    clearSession: ReturnType<typeof vi.fn>;
  };
  let router: Router;

  beforeEach(async () => {
    authMock = {
      user: user.asReadonly(),
      logout: vi.fn(() => of(undefined)),
      clearSession: vi.fn(),
    };

    await TestBed.configureTestingModule({
      imports: [TopbarComponent],
      providers: [provideRouter([]), { provide: AuthService, useValue: authMock }],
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

  it('expone la acción onToggleSidebar de forma directa', () => {
    const fixture = TestBed.createComponent(TopbarComponent);
    const spy = vi.fn();
    fixture.componentInstance.sidebarToggled.subscribe(spy);

    fixture.componentInstance.onToggleSidebar();

    expect(spy).toHaveBeenCalledTimes(1);
  });

  it('cierra sesión y navega al login', () => {
    const fixture = TestBed.createComponent(TopbarComponent);

    fixture.componentInstance.onUserMenuAction('logout');

    expect(authMock.logout).toHaveBeenCalledTimes(1);
    expect(router.navigate).toHaveBeenCalledWith(['/login'], {
      queryParams: { reason: 'logout' },
    });
  });
});

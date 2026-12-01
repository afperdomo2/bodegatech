import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ActivatedRoute, convertToParamMap, provideRouter, Router } from '@angular/router';
import type { ParamMap } from '@angular/router';
import { LoginComponent } from './login';
import { environment } from '../../../../../environments/environment';
import { ok } from '../../../../../testing/fixtures';
import type { AuthUser } from '../../../../core/models/auth.models';

describe('LoginComponent', () => {
  let httpMock: HttpTestingController;
  let router: Router;
  let routeMock: { snapshot: { queryParamMap: ParamMap } };

  const user: AuthUser = {
    id: 'user-1',
    name: 'Ana Pérez',
    email: 'ana@example.com',
    roles: ['OPERADOR'],
    isActive: true,
    lastLoginAt: null,
    createdAt: '2026-11-30T12:00:00',
  };

  beforeEach(async () => {
    routeMock = { snapshot: { queryParamMap: convertToParamMap({}) } };

    await TestBed.configureTestingModule({
      imports: [LoginComponent],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([]),
        { provide: ActivatedRoute, useValue: routeMock },
      ],
    }).compileComponents();

    httpMock = TestBed.inject(HttpTestingController);
    router = TestBed.inject(Router);
    vi.spyOn(router, 'navigateByUrl').mockResolvedValue(true);
  });

  afterEach(() => {
    httpMock.verify();
    vi.restoreAllMocks();
  });

  function setup(): {
    fixture: ReturnType<typeof TestBed.createComponent<LoginComponent>>;
    element: HTMLElement;
  } {
    const fixture = TestBed.createComponent(LoginComponent);
    fixture.detectChanges();
    return { fixture, element: fixture.nativeElement as HTMLElement };
  }

  function submit(element: HTMLElement): void {
    const form = element.querySelector('form') as HTMLFormElement;
    form.dispatchEvent(new Event('submit', { bubbles: true, cancelable: true }));
  }

  it('renderiza el formulario de acceso y el enlace de registro', () => {
    const { element } = setup();

    expect(element.querySelector('bt-logo-mark')).toBeTruthy();
    expect(element.querySelector('input[type="email"]')).toBeTruthy();
    expect(element.querySelector('input[type="password"]')).toBeTruthy();
    expect(element.querySelector('input[type="checkbox"]')).toBeTruthy();
    expect(element.textContent).toContain('Acceder');
    expect(element.textContent).toContain('Crear cuenta');
  });

  it('muestra los errores de validación al enviar vacío', () => {
    const { fixture, element } = setup();

    submit(element);
    fixture.detectChanges();

    expect(element.textContent).toContain('El email es obligatorio.');
    expect(element.textContent).toContain('La contraseña es obligatoria.');
  });

  it('valida el formato del email antes de llamar a la API', () => {
    const { fixture, element } = setup();
    fixture.componentInstance.email.set('no-es-un-email');
    fixture.componentInstance.password.set('Secret123!');
    fixture.detectChanges();

    submit(element);
    fixture.detectChanges();

    expect(element.textContent).toContain('Ingresa un email válido.');
    httpMock.expectNone(`${environment.apiUrl}/auth/login`);
  });

  it('alterna la visibilidad de la contraseña', () => {
    const { fixture, element } = setup();
    const toggle = element.querySelector(
      'button[aria-label="Mostrar contraseña"]',
    ) as HTMLButtonElement;

    toggle.click();
    fixture.detectChanges();

    expect(
      (element.querySelector('input[autocomplete="current-password"]') as HTMLInputElement).type,
    ).toBe('text');
    expect(element.querySelector('button[aria-label="Ocultar contraseña"]')).toBeTruthy();
  });

  it('envía las credenciales y redirige al dashboard al iniciar sesión', () => {
    const { fixture, element } = setup();
    fixture.componentInstance.email.set('ana@example.com');
    fixture.componentInstance.password.set('Secret123!');
    fixture.detectChanges();

    submit(element);

    const request = httpMock.expectOne(`${environment.apiUrl}/auth/login`);
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual({
      email: 'ana@example.com',
      password: 'Secret123!',
      rememberMe: false,
    });
    request.flush(ok(user));
    fixture.detectChanges();

    expect(router.navigateByUrl).toHaveBeenCalledWith('/dashboard');
  });

  it('muestra un error genérico cuando las credenciales son inválidas', () => {
    const { fixture, element } = setup();
    fixture.componentInstance.email.set('ana@example.com');
    fixture.componentInstance.password.set('incorrecta');
    fixture.detectChanges();

    submit(element);
    httpMock
      .expectOne(`${environment.apiUrl}/auth/login`)
      .flush({}, { status: 401, statusText: 'Unauthorized' });
    fixture.detectChanges();

    expect(element.textContent).toContain('Email o contraseña incorrectos.');
    expect(router.navigateByUrl).not.toHaveBeenCalled();
  });

  it('muestra el aviso de sesión expirada', () => {
    routeMock.snapshot.queryParamMap = convertToParamMap({ reason: 'expired' });

    const { element } = setup();

    expect(element.textContent).toContain('Tu sesión expiró.');
  });
});

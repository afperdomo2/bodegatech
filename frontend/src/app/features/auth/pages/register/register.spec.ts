import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter, Router } from '@angular/router';
import { RegisterComponent } from './register';
import { environment } from '../../../../../environments/environment';
import { ok } from '../../../../../testing/fixtures';
import type { AuthUser } from '../../../../core/models/auth.models';

describe('RegisterComponent', () => {
  let httpMock: HttpTestingController;
  let router: Router;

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
    await TestBed.configureTestingModule({
      imports: [RegisterComponent],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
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
    fixture: ReturnType<typeof TestBed.createComponent<RegisterComponent>>;
    element: HTMLElement;
  } {
    const fixture = TestBed.createComponent(RegisterComponent);
    fixture.detectChanges();
    return { fixture, element: fixture.nativeElement as HTMLElement };
  }

  function submit(element: HTMLElement): void {
    const form = element.querySelector('form') as HTMLFormElement;
    form.dispatchEvent(new Event('submit', { bubbles: true, cancelable: true }));
  }

  it('renderiza el formulario de registro', () => {
    const { element } = setup();

    expect(element.textContent).toContain('Crear cuenta');
    expect(element.querySelector('#register-name')).toBeTruthy();
    expect(element.querySelector('#register-email')).toBeTruthy();
    expect(element.querySelector('#register-password')).toBeTruthy();
    expect(element.querySelector('#register-confirm-password')).toBeTruthy();
    expect(element.querySelector('#register-remember-me')).toBeTruthy();
  });

  it('muestra los errores de validación al enviar vacío', () => {
    const { fixture, element } = setup();

    submit(element);
    fixture.detectChanges();

    expect(element.textContent).toContain('El nombre es obligatorio.');
    expect(element.textContent).toContain('El email es obligatorio.');
    expect(element.textContent).toContain('La contraseña es obligatoria.');
    expect(element.textContent).toContain('Confirma la contraseña.');
  });

  it('rechaza contraseñas que no coinciden', () => {
    const { fixture, element } = setup();
    fixture.componentInstance.name.set('Ana Pérez');
    fixture.componentInstance.email.set('ana@example.com');
    fixture.componentInstance.password.set('Secret123!');
    fixture.componentInstance.confirmPassword.set('Otra123!');
    fixture.detectChanges();

    submit(element);
    fixture.detectChanges();

    expect(element.textContent).toContain('Las contraseñas no coinciden.');
    httpMock.expectNone(`${environment.apiUrl}/auth/register`);
  });

  it('registra, inicia sesión y redirige al dashboard', () => {
    const { fixture, element } = setup();
    fixture.componentInstance.name.set('Ana Pérez');
    fixture.componentInstance.email.set('ana@example.com');
    fixture.componentInstance.password.set('Secret123!');
    fixture.componentInstance.confirmPassword.set('Secret123!');
    fixture.detectChanges();

    submit(element);

    const register = httpMock.expectOne(`${environment.apiUrl}/auth/register`);
    expect(register.request.method).toBe('POST');
    expect(register.request.body).toEqual({
      name: 'Ana Pérez',
      email: 'ana@example.com',
      password: 'Secret123!',
    });
    register.flush(ok(user));

    const login = httpMock.expectOne(`${environment.apiUrl}/auth/login`);
    expect(login.request.body).toEqual({
      email: 'ana@example.com',
      password: 'Secret123!',
      rememberMe: false,
    });
    login.flush(ok(user));
    fixture.detectChanges();

    expect(router.navigateByUrl).toHaveBeenCalledWith('/dashboard');
  });

  it('muestra un error cuando el email ya está registrado', () => {
    const { fixture, element } = setup();
    fixture.componentInstance.name.set('Ana Pérez');
    fixture.componentInstance.email.set('ana@example.com');
    fixture.componentInstance.password.set('Secret123!');
    fixture.componentInstance.confirmPassword.set('Secret123!');
    fixture.detectChanges();

    submit(element);
    httpMock
      .expectOne(`${environment.apiUrl}/auth/register`)
      .flush({}, { status: 409, statusText: 'Conflict' });
    fixture.detectChanges();

    expect(element.textContent).toContain('Ya existe una cuenta con ese email.');
    expect(router.navigateByUrl).not.toHaveBeenCalled();
  });
});

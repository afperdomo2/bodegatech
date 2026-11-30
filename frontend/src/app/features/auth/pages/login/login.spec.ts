import { TestBed } from '@angular/core/testing';
import { LoginComponent } from './login';

describe('LoginComponent', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({ imports: [LoginComponent] }).compileComponents();
  });

  afterEach(() => {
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

  it('renderiza el formulario de acceso', () => {
    const { element } = setup();

    expect(element.querySelector('bt-logo-mark')).toBeTruthy();
    expect(element.querySelector('input[type="email"]')).toBeTruthy();
    expect(element.querySelector('input[type="password"]')).toBeTruthy();
    expect(element.querySelector('input[type="checkbox"]')).toBeTruthy();
    expect(element.textContent).toContain('Acceder');
  });

  it('envía las credenciales escritas en el formulario', async () => {
    const log = vi.spyOn(console, 'log').mockImplementation(() => undefined);
    const { fixture, element } = setup();
    await fixture.whenStable();

    const email = element.querySelector('input[type="email"]') as HTMLInputElement;
    const password = element.querySelector('input[type="password"]') as HTMLInputElement;

    email.value = 'ana@bodegatech.com';
    email.dispatchEvent(new InputEvent('input', { bubbles: true }));
    password.value = 'secreta123';
    password.dispatchEvent(new InputEvent('input', { bubbles: true }));
    await fixture.whenStable();
    fixture.detectChanges();

    const form = element.querySelector('form') as HTMLFormElement;
    form.dispatchEvent(new Event('submit', { bubbles: true, cancelable: true }));
    fixture.detectChanges();

    expect(log).toHaveBeenCalledWith('Login:', {
      email: 'ana@bodegatech.com',
      password: 'secreta123',
    });
  });

  it('notifica la solicitud de recuperación de contraseña', () => {
    const log = vi.spyOn(console, 'log').mockImplementation(() => undefined);
    const { element } = setup();

    const forgotButton = Array.from(element.querySelectorAll('button')).find((button) =>
      button.textContent?.includes('¿Olvidaste tu contraseña?'),
    );
    forgotButton?.click();

    expect(log).toHaveBeenCalledWith('Forgot password');
  });
});

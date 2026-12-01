import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { ProfileComponent } from './profile';
import { AuthService } from '../../../../core/auth/auth.service';
import { ToastService } from '../../../../shared/services/toast.service';
import type { AuthUser } from '../../../../core/models/auth.models';

describe('ProfileComponent', () => {
  const user = signal<AuthUser | null>({
    id: 'user-1',
    name: 'Ana Pérez',
    email: 'ana@bodegatech.local',
    roles: ['ADMIN'],
    isActive: true,
    lastLoginAt: '2026-11-30T10:15:00',
    createdAt: '2026-11-20T09:00:00',
  });

  let authMock: {
    user: ReturnType<typeof user.asReadonly>;
    updateProfile: ReturnType<typeof vi.fn>;
    changePassword: ReturnType<typeof vi.fn>;
  };
  let toastMock: { success: ReturnType<typeof vi.fn>; error: ReturnType<typeof vi.fn> };

  beforeEach(async () => {
    authMock = {
      user: user.asReadonly(),
      updateProfile: vi.fn(() => of(user())),
      changePassword: vi.fn(() => of(void 0)),
    };
    toastMock = { success: vi.fn(), error: vi.fn() };

    await TestBed.configureTestingModule({
      imports: [ProfileComponent],
      providers: [
        { provide: AuthService, useValue: authMock },
        { provide: ToastService, useValue: toastMock },
      ],
    }).compileComponents();
  });

  function setup(): ReturnType<typeof TestBed.createComponent<ProfileComponent>> {
    const fixture = TestBed.createComponent(ProfileComponent);
    fixture.detectChanges();
    return fixture;
  }

  it('muestra los datos del usuario y sus roles', async () => {
    const fixture = setup();
    await fixture.whenStable();
    const element = fixture.nativeElement as HTMLElement;

    expect((element.querySelector('#profile-name') as HTMLInputElement).value).toBe('Ana Pérez');
    expect((element.querySelector('#profile-email') as HTMLInputElement).value).toBe(
      'ana@bodegatech.local',
    );
    expect((element.querySelector('#profile-roles') as HTMLInputElement).value).toBe(
      'Administrador',
    );
    expect(element.textContent).toContain('Miembro desde');
  });

  it('inicializa el nombre con el usuario autenticado', () => {
    const fixture = setup();

    expect(fixture.componentInstance.name()).toBe('Ana Pérez');
  });

  it('no guarda el perfil si el nombre está vacío', () => {
    const fixture = setup();
    fixture.componentInstance.name.set('   ');

    fixture.componentInstance.saveProfile();
    fixture.detectChanges();

    expect(fixture.componentInstance.showNameError()).toBe(true);
    expect(authMock.updateProfile).not.toHaveBeenCalled();
  });

  it('guarda el nombre sin espacios y avisa con un toast', () => {
    const fixture = setup();
    fixture.componentInstance.name.set('  Ana Actualizada  ');

    fixture.componentInstance.saveProfile();

    expect(authMock.updateProfile).toHaveBeenCalledWith({ name: 'Ana Actualizada' });
    expect(toastMock.success).toHaveBeenCalledWith('Perfil actualizado correctamente');
    expect(fixture.componentInstance.isSavingProfile()).toBe(false);
  });

  it('muestra el error al guardar el perfil', () => {
    authMock.updateProfile.mockReturnValue(
      throwError(() => ({ status: 409, message: 'No se pudo actualizar' })),
    );
    const fixture = setup();

    fixture.componentInstance.saveProfile();
    fixture.detectChanges();

    expect(fixture.componentInstance.profileError()).toBe('No se pudo actualizar');
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('No se pudo actualizar');
  });

  it('valida la contraseña nueva antes de enviarla', () => {
    const fixture = setup();
    const component = fixture.componentInstance;
    component.currentPassword.set('Actual123!');
    component.newPassword.set('corta');
    component.confirmPassword.set('otra');

    component.changePassword();
    fixture.detectChanges();

    expect(component.newPasswordError()).toBe('La contraseña debe tener al menos 8 caracteres.');
    expect(component.confirmPasswordError()).toBe('Las contraseñas no coinciden.');
    expect(authMock.changePassword).not.toHaveBeenCalled();
  });

  it('rechaza una nueva contraseña igual a la actual', () => {
    const fixture = setup();
    const component = fixture.componentInstance;
    component.currentPassword.set('Actual123!');
    component.newPassword.set('Actual123!');
    component.confirmPassword.set('Actual123!');

    component.changePassword();

    expect(component.newPasswordError()).toBe(
      'La nueva contraseña debe ser diferente a la actual.',
    );
    expect(authMock.changePassword).not.toHaveBeenCalled();
  });

  it('cambia la contraseña, limpia el formulario y avisa', () => {
    const fixture = setup();
    const component = fixture.componentInstance;
    component.currentPassword.set('Actual123!');
    component.newPassword.set('Nueva123!');
    component.confirmPassword.set('Nueva123!');

    component.changePassword();

    expect(authMock.changePassword).toHaveBeenCalledWith({
      currentPassword: 'Actual123!',
      newPassword: 'Nueva123!',
    });
    expect(component.currentPassword()).toBe('');
    expect(component.newPassword()).toBe('');
    expect(component.confirmPassword()).toBe('');
    expect(toastMock.success).toHaveBeenCalledWith(
      'Contraseña actualizada. Cerramos tus otras sesiones.',
    );
  });

  it('muestra el conflicto del backend cuando la contraseña actual es incorrecta', () => {
    authMock.changePassword.mockReturnValue(
      throwError(() => ({ status: 409, message: 'La contraseña actual no es correcta' })),
    );
    const fixture = setup();
    const component = fixture.componentInstance;
    component.currentPassword.set('Mala123!');
    component.newPassword.set('Nueva123!');
    component.confirmPassword.set('Nueva123!');

    component.changePassword();
    fixture.detectChanges();

    expect(component.passwordServerError()).toBe('La contraseña actual no es correcta');
    expect((fixture.nativeElement as HTMLElement).textContent).toContain(
      'La contraseña actual no es correcta',
    );
  });

  it('muestra los errores de campo del backend', () => {
    authMock.changePassword.mockReturnValue(
      throwError(() => ({
        status: 400,
        message: 'Errores de validación',
        fieldErrors: { newPassword: 'La contraseña debe tener entre 8 y 72 caracteres' },
      })),
    );
    const fixture = setup();
    const component = fixture.componentInstance;
    component.currentPassword.set('Actual123!');
    component.newPassword.set('Nueva123!');
    component.confirmPassword.set('Nueva123!');

    component.changePassword();
    fixture.detectChanges();

    expect(component.passwordFieldError('newPassword')).toBe(
      'La contraseña debe tener entre 8 y 72 caracteres',
    );
  });

  it('alterna la visibilidad de las contraseñas', () => {
    const fixture = setup();
    const component = fixture.componentInstance;
    const button = (fixture.nativeElement as HTMLElement).querySelector<HTMLButtonElement>(
      'button[aria-label="Mostrar contraseña actual"]',
    );

    button?.click();
    fixture.detectChanges();

    expect(component.showCurrentPassword()).toBe(true);
    expect(button?.getAttribute('aria-pressed')).toBe('true');
  });
});

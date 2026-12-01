import { TestBed } from '@angular/core/testing';
import { UserFormComponent } from './user-form.component';

describe('UserFormComponent', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({ imports: [UserFormComponent] }).compileComponents();
  });

  function setup(mode: 'create' | 'edit' = 'create') {
    const fixture = TestBed.createComponent(UserFormComponent);
    fixture.componentRef.setInput('mode', mode);
    fixture.detectChanges();
    return { fixture, component: fixture.componentInstance };
  }

  it('valida nombre, email, roles y contraseña en creación', () => {
    const { component } = setup();

    component.markAllTouched();

    expect(component.isValid()).toBe(false);
    expect(component.nameError()).toContain('obligatorio');
    expect(component.emailError()).toContain('obligatorio');
    expect(component.rolesError()).toContain('al menos un rol');
    expect(component.passwordError()).toContain('obligatoria');
  });

  it('acepta un formulario de creación válido', () => {
    const { component } = setup();
    component.name.set('Ana Pérez');
    component.email.set('ana@example.com');
    component.toggleRole('OPERADOR', true);
    component.password.set('Secret123!');

    expect(component.isValid()).toBe(true);
    expect(component.getValues()).toEqual({
      name: 'Ana Pérez',
      email: 'ana@example.com',
      roles: ['OPERADOR'],
      isActive: true,
      password: 'Secret123!',
    });
  });

  it('en edición no exige contraseña y bloquea rol/estado si lockAccess', () => {
    const fixture = TestBed.createComponent(UserFormComponent);
    fixture.componentRef.setInput('mode', 'edit');
    fixture.componentRef.setInput('lockAccess', true);
    fixture.componentRef.setInput('user', {
      id: '1',
      name: 'Ana',
      email: 'ana@example.com',
      roles: ['ADMIN'],
      isActive: true,
      lastLoginAt: null,
      createdAt: '',
      updatedAt: '',
      deletedAt: null,
      version: 0,
    });
    fixture.detectChanges();
    const component = fixture.componentInstance;
    component.toggleRole('OPERADOR', true);

    expect(component.isValid()).toBe(true);
    expect(component.getValues().roles).toEqual(['ADMIN']);
    expect(component.getValues().password).toBe('');
  });

  it('sincroniza los datos del usuario al editar', () => {
    const fixture = TestBed.createComponent(UserFormComponent);
    fixture.componentRef.setInput('mode', 'edit');
    fixture.componentRef.setInput('user', {
      id: '1',
      name: 'Ana',
      email: 'ana@example.com',
      roles: ['ADMIN'],
      isActive: false,
      lastLoginAt: null,
      createdAt: '',
      updatedAt: '',
      deletedAt: null,
      version: 0,
    });
    fixture.detectChanges();

    expect(fixture.componentInstance.name()).toBe('Ana');
    expect(fixture.componentInstance.roles().has('ADMIN')).toBe(true);
    expect(fixture.componentInstance.isActive()).toBe(false);
  });
});

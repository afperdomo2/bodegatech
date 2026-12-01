import { TestBed } from '@angular/core/testing';
import { UserPasswordFormComponent } from './user-password-form.component';

describe('UserPasswordFormComponent', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [UserPasswordFormComponent],
    }).compileComponents();
  });

  function setup() {
    const fixture = TestBed.createComponent(UserPasswordFormComponent);
    fixture.detectChanges();
    return { fixture, component: fixture.componentInstance };
  }

  it('valida longitud y confirmación', () => {
    const { component } = setup();
    component.markAllTouched();

    expect(component.isValid()).toBe(false);
    expect(component.passwordError()).toContain('obligatoria');
    expect(component.confirmError()).toContain('Confirma');
  });

  it('acepta una contraseña válida y confirmada', () => {
    const { component } = setup();
    component.newPassword.set('Secret123!');
    component.confirmPassword.set('Secret123!');

    expect(component.isValid()).toBe(true);
    expect(component.strength().label).toBe('Fuerte');
  });

  it('rechaza contraseñas que no coinciden', () => {
    const { component } = setup();
    component.newPassword.set('Secret123!');
    component.confirmPassword.set('Otra123!');

    expect(component.confirmError()).toContain('no coinciden');
    expect(component.isValid()).toBe(false);
  });
});

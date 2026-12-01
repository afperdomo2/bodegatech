import { Component, computed, effect, input, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { USER_ROLE_OPTIONS } from '../../../../../core/constants/user-role.constants';
import type { UserRole } from '../../../../../core/models/auth.models';
import type { UserDetail } from '../../../../../core/models/user.models';

const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

@Component({
  selector: 'bt-user-form',
  standalone: true,
  imports: [FormsModule],
  templateUrl: './user-form.component.html',
  styleUrl: './user-form.component.scss',
})
export class UserFormComponent {
  mode = input<'create' | 'edit'>('create');
  user = input<UserDetail | null>(null);
  loading = input(false);
  lockAccess = input(false);
  fieldErrors = input<Record<string, string>>({});

  readonly roleOptions = USER_ROLE_OPTIONS;

  readonly name = signal('');
  readonly email = signal('');
  readonly roles = signal<Set<UserRole>>(new Set());
  readonly isActive = signal(true);
  readonly password = signal('');
  readonly showPassword = signal(false);

  readonly nameTouched = signal(false);
  readonly emailTouched = signal(false);
  readonly rolesTouched = signal(false);
  readonly passwordTouched = signal(false);

  readonly nameError = computed(() => (this.name().trim() ? '' : 'El nombre es obligatorio.'));
  readonly emailError = computed(() => {
    const value = this.email().trim();
    if (!value) return 'El email es obligatorio.';
    return EMAIL_PATTERN.test(value) ? '' : 'Ingresa un email válido.';
  });
  readonly rolesError = computed(() =>
    this.roles().size > 0 ? '' : 'Selecciona al menos un rol.',
  );
  readonly passwordError = computed(() => {
    if (this.mode() === 'edit') return '';
    const value = this.password();
    if (!value) return 'La contraseña es obligatoria.';
    if (value.length < 8) return 'La contraseña debe tener al menos 8 caracteres.';
    return value.length > 72 ? 'La contraseña no puede superar los 72 caracteres.' : '';
  });

  readonly isValid = computed(
    () => !this.nameError() && !this.emailError() && !this.rolesError() && !this.passwordError(),
  );

  readonly hasErrors = computed(
    () =>
      !!this.nameError() || !!this.emailError() || !!this.rolesError() || !!this.passwordError(),
  );

  constructor() {
    effect(() => {
      const user = this.user();
      if (!user) return;
      this.name.set(user.name);
      this.email.set(user.email);
      this.roles.set(new Set(user.roles));
      this.isActive.set(user.isActive);
    });
  }

  reset(): void {
    this.name.set('');
    this.email.set('');
    this.roles.set(new Set());
    this.isActive.set(true);
    this.password.set('');
    this.showPassword.set(false);
    this.nameTouched.set(false);
    this.emailTouched.set(false);
    this.rolesTouched.set(false);
    this.passwordTouched.set(false);
  }

  markAllTouched(): void {
    this.nameTouched.set(true);
    this.emailTouched.set(true);
    this.rolesTouched.set(true);
    this.passwordTouched.set(true);
  }

  toggleRole(role: UserRole, checked: boolean): void {
    if (this.lockAccess()) return;
    const next = new Set(this.roles());
    if (checked) next.add(role);
    else next.delete(role);
    this.roles.set(next);
    this.rolesTouched.set(true);
  }

  togglePassword(): void {
    this.showPassword.update((visible) => !visible);
  }

  fieldError(field: string): string | undefined {
    return this.fieldErrors()[field];
  }

  getValues(): {
    name: string;
    email: string;
    roles: UserRole[];
    isActive: boolean;
    password: string;
  } {
    return {
      name: this.name().trim(),
      email: this.email().trim(),
      roles: Array.from(this.roles()),
      isActive: this.isActive(),
      password: this.password(),
    };
  }
}

import { Component, computed, input, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';

@Component({
  selector: 'bt-user-password-form',
  standalone: true,
  imports: [FormsModule],
  templateUrl: './user-password-form.component.html',
  styleUrl: './user-password-form.component.scss',
})
export class UserPasswordFormComponent {
  fieldErrors = input<Record<string, string>>({});

  readonly newPassword = signal('');
  readonly confirmPassword = signal('');
  readonly showPassword = signal(false);
  readonly touched = signal(false);

  readonly passwordError = computed(() => {
    const value = this.newPassword();
    if (!value) return 'La contraseña es obligatoria.';
    if (value.length < 8) return 'La contraseña debe tener al menos 8 caracteres.';
    return value.length > 72 ? 'La contraseña no puede superar los 72 caracteres.' : '';
  });

  readonly confirmError = computed(() => {
    if (!this.confirmPassword()) return 'Confirma la contraseña.';
    return this.confirmPassword() === this.newPassword() ? '' : 'Las contraseñas no coinciden.';
  });

  readonly isValid = computed(() => !this.passwordError() && !this.confirmError());

  readonly strength = computed(() => {
    const value = this.newPassword();
    if (!value) return { label: '', className: '' };
    let score = 0;
    if (value.length >= 8) score++;
    if (/[a-z]/.test(value)) score++;
    if (/[A-Z]/.test(value)) score++;
    if (/\d/.test(value)) score++;
    if (/[^A-Za-z0-9]/.test(value)) score++;
    if (score <= 2) return { label: 'Débil', className: 'text-error' };
    if (score <= 4) return { label: 'Media', className: 'text-warning' };
    return { label: 'Fuerte', className: 'text-success' };
  });

  markAllTouched(): void {
    this.touched.set(true);
  }

  reset(): void {
    this.newPassword.set('');
    this.confirmPassword.set('');
    this.showPassword.set(false);
    this.touched.set(false);
  }

  togglePassword(): void {
    this.showPassword.update((visible) => !visible);
  }

  fieldError(field: string): string | undefined {
    return this.fieldErrors()[field];
  }
}

import { DatePipe } from '@angular/common';
import {
  ChangeDetectionStrategy,
  Component,
  computed,
  inject,
  linkedSignal,
  signal,
} from '@angular/core';
import { FormsModule } from '@angular/forms';
import { AuthService } from '../../../../core/auth/auth.service';
import { getUserRoleLabel } from '../../../../core/constants/user-role.constants';
import type { AppError } from '../../../../core/models/api.models';
import { Button } from '../../../../shared/components/button/button';
import { PageHeader } from '../../../../shared/components/page-header/page-header';
import { ToastService } from '../../../../shared/services/toast.service';

const NAME_MAX_LENGTH = 100;
const PASSWORD_MIN_LENGTH = 8;
const PASSWORD_MAX_LENGTH = 72;

/**
 * Perfil del usuario autenticado.
 *
 * <p>Permite editar el nombre y cambiar la propia contraseña verificando la
 * actual. El email y los roles son de solo lectura: los gestiona un
 * administrador.
 */
@Component({
  selector: 'bt-profile',
  standalone: true,
  imports: [DatePipe, FormsModule, Button, PageHeader],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './profile.html',
  styleUrl: './profile.scss',
})
export class ProfileComponent {
  private auth = inject(AuthService);
  private toast = inject(ToastService);

  readonly user = this.auth.user;
  readonly roleLabels = computed(() => (this.user()?.roles ?? []).map(getUserRoleLabel));
  readonly userInitial = computed(() => {
    const name = this.user()?.name?.trim() ?? '';
    return name ? name.charAt(0).toUpperCase() : '?';
  });

  readonly name = linkedSignal(() => this.user()?.name ?? '');
  readonly nameTouched = signal(false);
  readonly isSavingProfile = signal(false);
  readonly profileError = signal<string | null>(null);

  readonly currentPassword = signal('');
  readonly newPassword = signal('');
  readonly confirmPassword = signal('');
  readonly currentTouched = signal(false);
  readonly newTouched = signal(false);
  readonly confirmTouched = signal(false);
  readonly showCurrentPassword = signal(false);
  readonly showNewPassword = signal(false);
  readonly showConfirmPassword = signal(false);
  readonly isSavingPassword = signal(false);
  readonly passwordServerError = signal<string | null>(null);
  readonly passwordFieldErrors = signal<Record<string, string>>({});

  readonly nameError = computed(() => {
    const value = this.name().trim();
    if (!value) {
      return 'El nombre es obligatorio.';
    }
    return value.length > NAME_MAX_LENGTH ? 'El nombre no puede superar los 100 caracteres.' : '';
  });

  readonly showNameError = computed(() => this.nameTouched() && !!this.nameError());

  readonly currentPasswordError = computed(() =>
    this.currentPassword() ? '' : 'Escribe tu contraseña actual.',
  );

  readonly newPasswordError = computed(() => {
    const value = this.newPassword();
    if (!value) {
      return 'La nueva contraseña es obligatoria.';
    }
    if (value.length < PASSWORD_MIN_LENGTH) {
      return 'La contraseña debe tener al menos 8 caracteres.';
    }
    if (value.length > PASSWORD_MAX_LENGTH) {
      return 'La contraseña no puede superar los 72 caracteres.';
    }
    if (value === this.currentPassword()) {
      return 'La nueva contraseña debe ser diferente a la actual.';
    }
    return '';
  });

  readonly confirmPasswordError = computed(() => {
    if (!this.confirmPassword()) {
      return 'Confirma la nueva contraseña.';
    }
    return this.confirmPassword() === this.newPassword() ? '' : 'Las contraseñas no coinciden.';
  });

  readonly showCurrentPasswordError = computed(
    () => this.currentTouched() && !!this.currentPasswordError(),
  );
  readonly showNewPasswordError = computed(() => this.newTouched() && !!this.newPasswordError());
  readonly showConfirmPasswordError = computed(
    () => this.confirmTouched() && !!this.confirmPasswordError(),
  );

  readonly isPasswordFormValid = computed(
    () => !this.currentPasswordError() && !this.newPasswordError() && !this.confirmPasswordError(),
  );

  readonly passwordStrength = computed(() => {
    const value = this.newPassword();
    if (!value) {
      return { label: '', className: '' };
    }

    let score = 0;
    if (value.length >= PASSWORD_MIN_LENGTH) score++;
    if (/[a-z]/.test(value)) score++;
    if (/[A-Z]/.test(value)) score++;
    if (/\d/.test(value)) score++;
    if (/[^A-Za-z0-9]/.test(value)) score++;

    if (score <= 2) {
      return { label: 'Débil', className: 'text-error' };
    }
    if (score <= 4) {
      return { label: 'Media', className: 'text-warning' };
    }
    return { label: 'Fuerte', className: 'text-success' };
  });

  saveProfile(): void {
    this.nameTouched.set(true);
    this.profileError.set(null);

    if (this.nameError() || this.isSavingProfile()) {
      return;
    }

    this.isSavingProfile.set(true);
    this.auth.updateProfile({ name: this.name().trim() }).subscribe({
      next: () => {
        this.isSavingProfile.set(false);
        this.toast.success('Perfil actualizado correctamente');
      },
      error: (error: AppError) => {
        this.isSavingProfile.set(false);
        this.profileError.set(this.mapProfileError(error));
      },
    });
  }

  changePassword(): void {
    this.currentTouched.set(true);
    this.newTouched.set(true);
    this.confirmTouched.set(true);
    this.passwordServerError.set(null);
    this.passwordFieldErrors.set({});

    if (!this.isPasswordFormValid() || this.isSavingPassword()) {
      return;
    }

    this.isSavingPassword.set(true);
    this.auth
      .changePassword({
        currentPassword: this.currentPassword(),
        newPassword: this.newPassword(),
      })
      .subscribe({
        next: () => {
          this.isSavingPassword.set(false);
          this.clearPasswordForm();
          this.toast.success('Contraseña actualizada. Cerramos tus otras sesiones.');
        },
        error: (error: AppError) => {
          this.isSavingPassword.set(false);
          this.passwordFieldErrors.set(error.fieldErrors ?? {});
          this.passwordServerError.set(this.mapPasswordError(error));
        },
      });
  }

  toggleCurrentPassword(): void {
    this.showCurrentPassword.update((visible) => !visible);
  }

  toggleNewPassword(): void {
    this.showNewPassword.update((visible) => !visible);
  }

  toggleConfirmPassword(): void {
    this.showConfirmPassword.update((visible) => !visible);
  }

  passwordFieldError(field: string): string | undefined {
    return this.passwordFieldErrors()[field];
  }

  private clearPasswordForm(): void {
    this.currentPassword.set('');
    this.newPassword.set('');
    this.confirmPassword.set('');
    this.currentTouched.set(false);
    this.newTouched.set(false);
    this.confirmTouched.set(false);
    this.showCurrentPassword.set(false);
    this.showNewPassword.set(false);
    this.showConfirmPassword.set(false);
  }

  private mapProfileError(error: AppError): string {
    if (error.status === 0) {
      return 'No se pudo conectar con el servidor. Verifica tu conexión e intenta de nuevo.';
    }
    return error.message || 'No se pudo actualizar el perfil. Intenta de nuevo.';
  }

  private mapPasswordError(error: AppError): string {
    if (error.status === 0) {
      return 'No se pudo conectar con el servidor. Verifica tu conexión e intenta de nuevo.';
    }
    return error.message || 'No se pudo cambiar la contraseña. Intenta de nuevo.';
  }
}

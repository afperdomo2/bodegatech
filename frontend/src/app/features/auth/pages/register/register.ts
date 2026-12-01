import { Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { AuthService } from '../../../../core/auth/auth.service';
import { safeReturnUrl } from '../../../../core/auth/auth.guard';
import { RuntimeConfigService } from '../../../../core/config/runtime-config.service';
import type { AppError } from '../../../../core/models/api.models';
import { AuthShellComponent } from '../../components/auth-shell/auth-shell';
import { Button } from '../../../../shared/components/button/button';

const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

@Component({
  selector: 'bt-register',
  standalone: true,
  imports: [FormsModule, RouterLink, AuthShellComponent, Button],
  templateUrl: './register.html',
  styleUrl: './register.scss',
})
export class RegisterComponent {
  private auth = inject(AuthService);
  private router = inject(Router);
  private route = inject(ActivatedRoute);

  readonly registrationEnabled = inject(RuntimeConfigService).registrationEnabled;

  readonly name = signal('');
  readonly email = signal('');
  readonly password = signal('');
  readonly confirmPassword = signal('');
  readonly rememberMe = signal(false);
  readonly showPassword = signal(false);
  readonly showConfirmPassword = signal(false);
  readonly isSubmitting = signal(false);
  readonly serverError = signal<string | null>(null);

  readonly nameTouched = signal(false);
  readonly emailTouched = signal(false);
  readonly passwordTouched = signal(false);
  readonly confirmTouched = signal(false);

  readonly nameError = computed(() => {
    const value = this.name().trim();
    if (!value) {
      return 'El nombre es obligatorio.';
    }
    return value.length > 100 ? 'El nombre no puede superar los 100 caracteres.' : '';
  });

  readonly emailError = computed(() => {
    const value = this.email().trim();
    if (!value) {
      return 'El email es obligatorio.';
    }
    return EMAIL_PATTERN.test(value) ? '' : 'Ingresa un email válido.';
  });

  readonly passwordError = computed(() => {
    const value = this.password();
    if (!value) {
      return 'La contraseña es obligatoria.';
    }
    if (value.length < 8) {
      return 'La contraseña debe tener al menos 8 caracteres.';
    }
    return value.length > 72 ? 'La contraseña no puede superar los 72 caracteres.' : '';
  });

  readonly confirmError = computed(() => {
    if (!this.confirmPassword()) {
      return 'Confirma la contraseña.';
    }
    return this.confirmPassword() === this.password() ? '' : 'Las contraseñas no coinciden.';
  });

  readonly showNameError = computed(() => this.nameTouched() && !!this.nameError());
  readonly showEmailError = computed(() => this.emailTouched() && !!this.emailError());
  readonly showPasswordError = computed(() => this.passwordTouched() && !!this.passwordError());
  readonly showConfirmError = computed(() => this.confirmTouched() && !!this.confirmError());

  readonly isValid = computed(
    () => !this.nameError() && !this.emailError() && !this.passwordError() && !this.confirmError(),
  );

  readonly passwordStrength = computed(() => {
    const value = this.password();
    if (!value) {
      return { label: '', className: '' };
    }

    let score = 0;
    if (value.length >= 8) score++;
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

  onNameChange(value: string): void {
    this.name.set(value);
    this.serverError.set(null);
  }

  onEmailChange(value: string): void {
    this.email.set(value);
    this.serverError.set(null);
  }

  onPasswordChange(value: string): void {
    this.password.set(value);
    this.serverError.set(null);
  }

  onConfirmChange(value: string): void {
    this.confirmPassword.set(value);
    this.serverError.set(null);
  }

  onRememberMeChange(value: boolean): void {
    this.rememberMe.set(value);
  }

  togglePassword(): void {
    this.showPassword.update((visible) => !visible);
  }

  toggleConfirmPassword(): void {
    this.showConfirmPassword.update((visible) => !visible);
  }

  onSubmit(): void {
    this.nameTouched.set(true);
    this.emailTouched.set(true);
    this.passwordTouched.set(true);
    this.confirmTouched.set(true);
    this.serverError.set(null);

    if (!this.isValid() || this.isSubmitting()) {
      return;
    }

    this.isSubmitting.set(true);
    const email = this.email().trim();
    const password = this.password();

    this.auth.register({ name: this.name().trim(), email, password }).subscribe({
      next: () => {
        this.auth.login({ email, password, rememberMe: this.rememberMe() }).subscribe({
          next: () => {
            const returnUrl = this.route.snapshot.queryParamMap.get('returnUrl');
            void this.router.navigateByUrl(safeReturnUrl(returnUrl));
          },
          error: () => {
            this.isSubmitting.set(false);
            void this.router.navigate(['/login'], {
              queryParams: { registered: 1, email },
            });
          },
        });
      },
      error: (error: AppError) => {
        this.isSubmitting.set(false);
        this.serverError.set(this.mapError(error));
      },
    });
  }

  private mapError(error: AppError): string {
    if (error.status === 0) {
      return 'No se pudo conectar con el servidor. Verifica tu conexión e intenta de nuevo.';
    }
    if (error.status === 409) {
      return 'Ya existe una cuenta con ese email.';
    }
    if (error.status === 403) {
      return 'El registro de nuevas cuentas está deshabilitado.';
    }
    return error.message || 'No se pudo crear la cuenta. Intenta de nuevo.';
  }
}

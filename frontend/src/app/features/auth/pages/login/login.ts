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
  selector: 'bt-login',
  standalone: true,
  imports: [FormsModule, RouterLink, AuthShellComponent, Button],
  templateUrl: './login.html',
  styleUrl: './login.scss',
})
export class LoginComponent {
  private auth = inject(AuthService);
  private router = inject(Router);
  private route = inject(ActivatedRoute);

  readonly registrationEnabled = inject(RuntimeConfigService).registrationEnabled;
  readonly sessionExpired = this.route.snapshot.queryParamMap.get('reason') === 'expired';
  readonly sessionClosed = this.route.snapshot.queryParamMap.get('reason') === 'logout';
  readonly justRegistered = this.route.snapshot.queryParamMap.get('registered') === '1';

  readonly email = signal(this.route.snapshot.queryParamMap.get('email') ?? '');
  readonly password = signal('');
  readonly rememberMe = signal(false);
  readonly showPassword = signal(false);
  readonly isSubmitting = signal(false);
  readonly serverError = signal<string | null>(null);

  readonly emailTouched = signal(false);
  readonly passwordTouched = signal(false);

  readonly emailError = computed(() => {
    const value = this.email().trim();
    if (!value) {
      return 'El email es obligatorio.';
    }
    return EMAIL_PATTERN.test(value) ? '' : 'Ingresa un email válido.';
  });

  readonly passwordError = computed(() => (this.password() ? '' : 'La contraseña es obligatoria.'));

  readonly showEmailError = computed(() => this.emailTouched() && !!this.emailError());
  readonly showPasswordError = computed(() => this.passwordTouched() && !!this.passwordError());
  readonly isValid = computed(() => !this.emailError() && !this.passwordError());

  onEmailChange(value: string): void {
    this.email.set(value);
    this.serverError.set(null);
  }

  onPasswordChange(value: string): void {
    this.password.set(value);
    this.serverError.set(null);
  }

  onRememberMeChange(value: boolean): void {
    this.rememberMe.set(value);
  }

  togglePassword(): void {
    this.showPassword.update((visible) => !visible);
  }

  onSubmit(): void {
    this.emailTouched.set(true);
    this.passwordTouched.set(true);
    this.serverError.set(null);

    if (!this.isValid() || this.isSubmitting()) {
      return;
    }

    this.isSubmitting.set(true);
    this.auth
      .login({
        email: this.email().trim(),
        password: this.password(),
        rememberMe: this.rememberMe(),
      })
      .subscribe({
        next: () => {
          const returnUrl = this.route.snapshot.queryParamMap.get('returnUrl');
          void this.router.navigateByUrl(safeReturnUrl(returnUrl));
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
    if (error.status === 401) {
      return 'Email o contraseña incorrectos.';
    }
    return error.message || 'No se pudo iniciar sesión. Intenta de nuevo.';
  }
}

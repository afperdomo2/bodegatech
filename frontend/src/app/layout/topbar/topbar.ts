import { Component, inject, output, signal } from '@angular/core';
import { Router } from '@angular/router';
import { AuthService } from '../../core/auth/auth.service';
import type { AppError } from '../../core/models/api.models';
import { UserMenu } from '../../shared/components/user-menu/user-menu';
import { ToastService } from '../../shared/services/toast.service';

@Component({
  selector: 'bt-topbar',
  standalone: true,
  imports: [UserMenu],
  templateUrl: './topbar.html',
  styleUrl: './topbar.scss',
})
export class TopbarComponent {
  private auth = inject(AuthService);
  private router = inject(Router);
  private toast = inject(ToastService);

  readonly user = this.auth.user;
  readonly isLoggingOut = signal(false);

  sidebarToggled = output<void>();

  onToggleSidebar(): void {
    this.sidebarToggled.emit();
  }

  onProfileSelected(): void {
    void this.router.navigate(['/profile']);
  }

  onLogoutSelected(): void {
    if (this.isLoggingOut()) {
      return;
    }
    this.isLoggingOut.set(true);

    this.auth.logout().subscribe({
      next: () => {
        this.isLoggingOut.set(false);
        void this.router.navigate(['/login'], { queryParams: { reason: 'logout' } });
      },
      error: (error: AppError) => {
        this.isLoggingOut.set(false);
        if (error.status === 401 || error.status === 403) {
          this.auth.clearSession();
          void this.router.navigate(['/login'], { queryParams: { reason: 'logout' } });
          return;
        }
        this.toast.error('No se pudo cerrar sesión. Intenta de nuevo.');
      },
    });
  }
}

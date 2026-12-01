import { Component, computed, inject, output } from '@angular/core';
import { Router } from '@angular/router';
import { AuthService } from '../../core/auth/auth.service';
import type { AppError } from '../../core/models/api.models';
import { DropdownMenu } from '../../shared/components/dropdown-menu/dropdown-menu';
import type { DropdownMenuItem } from '../../shared/components/dropdown-menu/dropdown-menu';
import { ToastService } from '../../shared/services/toast.service';

@Component({
  selector: 'bt-topbar',
  standalone: true,
  imports: [DropdownMenu],
  templateUrl: './topbar.html',
  styleUrl: './topbar.scss',
})
export class TopbarComponent {
  private auth = inject(AuthService);
  private router = inject(Router);
  private toast = inject(ToastService);

  readonly userName = computed(() => this.auth.user()?.name ?? '');
  readonly userEmail = computed(() => this.auth.user()?.email ?? '');
  readonly userInitial = computed(() => {
    const name = this.userName().trim();
    return name ? name.charAt(0).toUpperCase() : '?';
  });

  readonly userMenuItems: DropdownMenuItem[] = [
    { value: 'logout', label: 'Cerrar sesión', icon: 'logout' },
  ];

  sidebarToggled = output<void>();

  onToggleSidebar(): void {
    this.sidebarToggled.emit();
  }

  onUserMenuAction(action: string): void {
    if (action !== 'logout') {
      return;
    }

    this.auth.logout().subscribe({
      next: () => {
        void this.router.navigate(['/login'], { queryParams: { reason: 'logout' } });
      },
      error: (error: AppError) => {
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

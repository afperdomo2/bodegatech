import { Component, computed, inject, input, output } from '@angular/core';
import { RouterLink, RouterLinkActive } from '@angular/router';
import { CommonModule } from '@angular/common';
import { LogoMark } from '../../shared/components/logo-mark/logo-mark';
import { AuthService } from '../../core/auth/auth.service';

interface MenuItem {
  label: string;
  path: string;
  icon: string;
  /** Si es `true`, solo se marca activo cuando la URL coincide exactamente (evita marcar el padre en rutas hijas). */
  exact?: boolean;
}

interface _MenuSection {
  title: string;
  items: MenuItem[];
}

@Component({
  selector: 'bt-sidebar',
  standalone: true,
  imports: [RouterLink, RouterLinkActive, CommonModule, LogoMark],
  templateUrl: './sidebar.html',
  styleUrl: './sidebar.scss',
})
export class SidebarComponent {
  private auth = inject(AuthService);

  isSidebarOpen = input(false);
  sidebarToggled = output<void>();

  readonly mainMenuItems = computed<MenuItem[]>(() => [
    { label: 'Dashboard', path: '/dashboard', icon: 'dashboard' },
    { label: 'Reportes', path: '/reports', icon: 'assessment' },
    ...(this.auth.isAdmin()
      ? [{ label: 'Administración', path: '/admin', icon: 'admin_panel_settings' }]
      : []),
  ]);

  inventoryMenuItems: MenuItem[] = [
    { label: 'Inventario', path: '/inventory', icon: 'inventory_2', exact: true },
    { label: 'Movimientos', path: '/inventory/movements', icon: 'swap_vert' },
    { label: 'Registrar Movimiento', path: '/inventory/movements-register', icon: 'swap_horiz' },
  ];

  parametrizationMenuItems: MenuItem[] = [
    { label: 'Categorías', path: '/parametrization/categories', icon: 'category' },
    { label: 'Unidades de Medida', path: '/parametrization/units', icon: 'scale' },
    { label: 'Productos', path: '/parametrization/products', icon: 'inventory' },
    { label: 'Proveedores', path: '/parametrization/suppliers', icon: 'local_shipping' },
    { label: 'Bodegas', path: '/parametrization/warehouses', icon: 'warehouse' },
  ];

  footerMenuItems: MenuItem[] = [
    { label: 'Soporte', path: '/support', icon: 'help' },
    { label: 'Configuración', path: '/settings', icon: 'settings' },
  ];

  closeSidebar(): void {
    this.sidebarToggled.emit();
  }

  closeSidebarOnMobile(): void {
    if (window.innerWidth < 768) {
      this.sidebarToggled.emit();
    }
  }

  getMenuItemFill(_path: string): string {
    // Detectar si el item está activo - esto es visual, el routerLinkActive se encarga del activo real
    return "'FILL' 0";
  }
}

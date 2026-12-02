import { Component, computed, inject, input, output } from '@angular/core';
import { RouterLink, RouterLinkActive } from '@angular/router';
import { CommonModule } from '@angular/common';
import { LogoMark } from '../../shared/components/logo-mark/logo-mark';
import { AuthService } from '../../core/auth/auth.service';
import type { Permission } from '../../core/auth/permissions';

interface MenuItem {
  label: string;
  path: string;
  icon: string;
  /** Si es `true`, solo se marca activo cuando la URL coincide exactamente (evita marcar el padre en rutas hijas). */
  exact?: boolean;
  /** Permiso necesario para ver el ítem; sin permiso, visible para cualquier sesión. */
  permission?: Permission;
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

  readonly mainMenuItems = computed<MenuItem[]>(() =>
    this.visible([
      { label: 'Dashboard', path: '/dashboard', icon: 'dashboard' },
      { label: 'Reportes', path: '/reports', icon: 'assessment', permission: 'reports:read' },
      {
        label: 'Administración',
        path: '/admin',
        icon: 'admin_panel_settings',
        permission: 'users:manage',
      },
    ]),
  );

  readonly inventoryMenuItems = computed<MenuItem[]>(() =>
    this.visible([
      { label: 'Inventario', path: '/inventory', icon: 'inventory_2', exact: true },
      { label: 'Movimientos', path: '/inventory/movements', icon: 'swap_vert' },
      {
        label: 'Registrar Movimiento',
        path: '/inventory/movements-register',
        icon: 'swap_horiz',
        permission: 'movements:register',
      },
    ]),
  );

  readonly parametrizationMenuItems = computed<MenuItem[]>(() =>
    this.visible([
      { label: 'Categorías', path: '/parametrization/categories', icon: 'category' },
      { label: 'Unidades de Medida', path: '/parametrization/units', icon: 'scale' },
      { label: 'Productos', path: '/parametrization/products', icon: 'inventory' },
      { label: 'Proveedores', path: '/parametrization/suppliers', icon: 'local_shipping' },
      { label: 'Bodegas', path: '/parametrization/warehouses', icon: 'warehouse' },
    ]),
  );

  readonly canAddProduct = computed(() => this.auth.can('products:write'));

  private visible(items: MenuItem[]): MenuItem[] {
    return items.filter((item) => !item.permission || this.auth.can(item.permission));
  }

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

import {
  ChangeDetectionStrategy,
  Component,
  ElementRef,
  HostListener,
  Injector,
  afterNextRender,
  computed,
  inject,
  input,
  output,
  signal,
  viewChild,
} from '@angular/core';
import { getUserRoleLabel } from '../../../core/constants/user-role.constants';
import type { AuthUser } from '../../../core/models/auth.models';

/**
 * Menú de acciones del usuario autenticado.
 *
 * <p>El disparador es todo el bloque de identidad (avatar, nombre y email), no
 * un botón de tres puntos: es un menú de cuenta, no un selector de filtros.
 * Soporta teclado (flechas, Home/End, Escape) y cierre al hacer clic fuera.
 */
@Component({
  selector: 'bt-user-menu',
  standalone: true,
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="relative">
      <button
        #trigger
        type="button"
        (click)="toggle()"
        (keydown.arrowdown)="openAndFocus($event)"
        class="flex items-center gap-3 rounded-xl px-2 py-1.5 transition-colors hover:bg-surface-container focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary/40"
        aria-haspopup="menu"
        aria-label="Menú de usuario"
        [attr.aria-expanded]="isOpen()"
      >
        <span class="hidden min-w-0 flex-col items-end sm:flex">
          <span class="max-w-[12rem] truncate text-sm font-medium text-on-surface">{{
            user()?.name
          }}</span>
          <span class="max-w-[12rem] truncate text-xs text-on-surface-variant">{{
            user()?.email
          }}</span>
        </span>
        <span
          class="flex h-10 w-10 items-center justify-center rounded-full bg-primary/10 font-bold text-primary"
          aria-hidden="true"
          >{{ userInitial() }}</span
        >
        <span
          class="material-symbols-outlined text-lg text-on-surface-variant transition-transform duration-200"
          [class.rotate-180]="isOpen()"
          aria-hidden="true"
          >expand_more</span
        >
      </button>

      @if (isOpen()) {
        <div
          #panel
          role="menu"
          aria-label="Menú de usuario"
          (keydown)="onPanelKeydown($event)"
          class="absolute right-0 z-40 mt-2 w-[17rem] animate-fade-in overflow-hidden rounded-xl border border-outline-variant bg-surface-container-lowest shadow-lg"
        >
          <div class="flex items-start gap-3 border-b border-outline-variant px-4 py-3">
            <span
              class="flex h-10 w-10 shrink-0 items-center justify-center rounded-full bg-primary/10 font-bold text-primary"
              aria-hidden="true"
              >{{ userInitial() }}</span
            >
            <div class="min-w-0">
              <p class="truncate text-sm font-semibold text-on-surface">{{ user()?.name }}</p>
              <p class="truncate text-xs text-on-surface-variant">{{ user()?.email }}</p>
              <div class="mt-1 flex flex-wrap gap-1">
                @for (label of roleLabels(); track label) {
                  <span
                    class="rounded-full bg-primary/10 px-2 py-0.5 text-[0.6875rem] font-medium text-primary"
                    >{{ label }}</span
                  >
                }
              </div>
            </div>
          </div>

          <div class="p-1.5">
            <button
              type="button"
              role="menuitem"
              (click)="selectProfile()"
              class="flex w-full items-center gap-2 rounded-lg px-3 py-2 text-left text-sm text-on-surface transition-colors hover:bg-surface-container focus-visible:bg-surface-container focus-visible:outline-none"
            >
              <span
                class="material-symbols-outlined text-lg text-on-surface-variant"
                aria-hidden="true"
                >person</span
              >
              Mi perfil
            </button>
            <button
              type="button"
              role="menuitem"
              (click)="selectLogout()"
              [disabled]="isLoggingOut()"
              class="flex w-full items-center gap-2 rounded-lg px-3 py-2 text-left text-sm text-error transition-colors hover:bg-error/10 focus-visible:bg-error/10 focus-visible:outline-none disabled:cursor-not-allowed disabled:opacity-60"
            >
              @if (isLoggingOut()) {
                <span class="material-symbols-outlined animate-spin text-lg" aria-hidden="true"
                  >progress_activity</span
                >
                Cerrando sesión…
              } @else {
                <span class="material-symbols-outlined text-lg" aria-hidden="true">logout</span>
                Cerrar sesión
              }
            </button>
          </div>
        </div>
      }
    </div>
  `,
})
export class UserMenu {
  private host = inject(ElementRef<HTMLElement>);
  private injector = inject(Injector);
  private trigger = viewChild<ElementRef<HTMLButtonElement>>('trigger');
  private panel = viewChild<ElementRef<HTMLElement>>('panel');

  user = input<AuthUser | null>(null);
  isLoggingOut = input(false);

  profileSelected = output<void>();
  logoutSelected = output<void>();

  readonly isOpen = signal(false);

  readonly userInitial = computed(() => {
    const name = this.user()?.name?.trim() ?? '';
    return name ? name.charAt(0).toUpperCase() : '?';
  });

  readonly roleLabels = computed(() => (this.user()?.roles ?? []).map(getUserRoleLabel));

  toggle(): void {
    if (this.isOpen()) {
      this.close();
    } else {
      this.open();
    }
  }

  openAndFocus(event: Event): void {
    event.preventDefault();
    this.open();
  }

  open(): void {
    if (this.isLoggingOut()) {
      return;
    }
    this.isOpen.set(true);
    afterNextRender(() => this.focusItem(0), { injector: this.injector });
  }

  close(): void {
    if (!this.isOpen()) {
      return;
    }
    this.isOpen.set(false);
    this.trigger()?.nativeElement.focus();
  }

  selectProfile(): void {
    this.isOpen.set(false);
    this.profileSelected.emit();
  }

  selectLogout(): void {
    if (this.isLoggingOut()) {
      return;
    }
    this.isOpen.set(false);
    this.logoutSelected.emit();
  }

  onPanelKeydown(event: KeyboardEvent): void {
    const items = this.menuItems();
    if (items.length === 0) {
      return;
    }
    const current = items.indexOf(document.activeElement as HTMLButtonElement);

    switch (event.key) {
      case 'ArrowDown':
        event.preventDefault();
        items[(current + 1) % items.length].focus();
        break;
      case 'ArrowUp':
        event.preventDefault();
        items[(current - 1 + items.length) % items.length].focus();
        break;
      case 'Home':
        event.preventDefault();
        items[0].focus();
        break;
      case 'End':
        event.preventDefault();
        items[items.length - 1].focus();
        break;
      case 'Escape':
        event.preventDefault();
        this.close();
        break;
    }
  }

  @HostListener('document:click', ['$event'])
  onDocumentClick(event: MouseEvent): void {
    if (this.isOpen() && !this.host.nativeElement.contains(event.target as Node)) {
      this.isOpen.set(false);
    }
  }

  @HostListener('document:keydown.escape')
  onEscape(): void {
    this.close();
  }

  private menuItems(): HTMLButtonElement[] {
    const panel = this.panel()?.nativeElement;
    return panel ? Array.from(panel.querySelectorAll<HTMLButtonElement>('[role="menuitem"]')) : [];
  }

  private focusItem(index: number): void {
    this.menuItems()[index]?.focus();
  }
}

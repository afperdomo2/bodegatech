import {
  ChangeDetectionStrategy,
  Component,
  ElementRef,
  HostListener,
  inject,
  input,
  output,
  signal,
} from '@angular/core';

export interface DropdownMenuItem {
  value: string;
  label: string;
  icon?: string;
}

/**
 * Menú desplegable genérico para acciones o selección única.
 * Cierra al elegir una opción, al hacer clic fuera o con Escape.
 */
@Component({
  selector: 'bt-dropdown-menu',
  standalone: true,
  imports: [],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="relative">
      <button
        type="button"
        (click)="toggle()"
        class="inline-flex items-center gap-2 rounded-lg border border-outline-variant bg-surface-container px-3 py-2 text-sm font-medium text-on-surface transition-colors duration-fast hover:border-outline hover:bg-surface-container-high"
        aria-haspopup="menu"
        [attr.aria-label]="ariaLabel() || null"
        [attr.aria-expanded]="isOpen()"
      >
        @if (icon()) {
          <span class="material-symbols-outlined text-lg">{{ icon() }}</span>
        }
        <span>{{ label() }}</span>
        <span class="material-symbols-outlined text-lg">expand_more</span>
      </button>

      @if (isOpen()) {
        <div
          class="absolute right-0 z-30 mt-2 w-[16rem] animate-fade-in rounded-xl border border-outline-variant bg-surface-container-lowest p-1.5 shadow-lg"
          role="menu"
        >
          @for (item of items(); track item.value) {
            <button
              type="button"
              role="menuitemradio"
              [attr.aria-checked]="item.value === value()"
              (click)="choose(item.value)"
              [class]="
                'flex w-full items-center gap-2 rounded-lg px-3 py-2 text-left text-sm transition-colors ' +
                (item.value === value()
                  ? 'bg-primary/5 font-medium text-primary'
                  : 'text-on-surface hover:bg-surface-container')
              "
            >
              @if (item.value === value()) {
                <span class="material-symbols-outlined text-lg">check</span>
              } @else if (item.icon) {
                <span class="material-symbols-outlined text-lg text-on-surface-variant">{{
                  item.icon
                }}</span>
              }
              <span>{{ item.label }}</span>
            </button>
          }
        </div>
      }
    </div>
  `,
})
export class DropdownMenu {
  private host = inject(ElementRef<HTMLElement>);

  label = input<string>('');
  icon = input<string>('tune');
  items = input<DropdownMenuItem[]>([]);
  value = input<string>('');
  /** Etiqueta para lectores de pantalla cuando el trigger muestra el valor activo. */
  ariaLabel = input<string>('');
  itemSelect = output<string>();

  readonly isOpen = signal(false);

  toggle(): void {
    this.isOpen.update((open) => !open);
  }

  choose(value: string): void {
    this.isOpen.set(false);
    if (value !== this.value()) {
      this.itemSelect.emit(value);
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
    this.isOpen.set(false);
  }
}

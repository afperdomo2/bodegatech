import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';

export type ButtonVariant = 'primary' | 'secondary' | 'ghost' | 'danger' | 'link';
export type ButtonSize = 'sm' | 'md' | 'lg';
export type ButtonType = 'button' | 'submit' | 'reset';

/**
 * Botón estándar del sistema de diseño.
 *
 * Centraliza estados (default, hover, disabled, loading) en un solo lugar.
 * Mientras `loading` es true el botón queda bloqueado, expone `aria-busy` y
 * muestra un spinner para que el usuario sepa que la acción está en curso.
 *
 * El evento nativo `(click)` del host se usa para las acciones; un botón
 * deshabilitado no lo emite.
 */
@Component({
  selector: 'bt-button',
  standalone: true,
  imports: [],
  templateUrl: './button.html',
  styleUrl: './button.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: {
    '[class.bt-button--full]': 'fullWidth()',
  },
})
export class Button {
  variant = input<ButtonVariant>('primary');
  size = input<ButtonSize>('md');
  type = input<ButtonType>('button');
  loading = input<boolean>(false);
  disabled = input<boolean>(false);
  fullWidth = input<boolean>(false);
  /** Nombre de icono de Material Symbols mostrado antes del contenido. */
  icon = input<string>('');
  /** Texto alternativo visible mientras `loading` es true. */
  loadingLabel = input<string>('');
  /** Ancho mínimo CSS, útil para evitar saltos de layout al aparecer el spinner. */
  minWidth = input<string>('');
  ariaLabel = input<string>('');

  protected readonly isBlocked = computed(() => this.disabled() || this.loading());

  protected readonly classes = computed(() => {
    const sizes: Record<ButtonSize, string> = {
      sm: 'px-3 py-1.5 text-sm',
      md: 'px-4 py-2 text-sm',
      lg: 'px-6 py-2.5 text-base',
    };

    const variants: Record<ButtonVariant, string> = {
      primary: 'bg-primary text-on-primary hover:bg-primary-600',
      secondary:
        'border border-outline-variant bg-surface-container text-on-surface hover:bg-surface-container-high hover:border-outline',
      ghost: 'text-on-surface-variant hover:bg-surface-container',
      danger: 'bg-error text-on-error hover:bg-error/90',
      link: 'text-primary hover:bg-primary/10',
    };

    const base =
      'inline-flex items-center justify-center gap-2 rounded-lg font-medium transition-colors duration-fast ' +
      'disabled:cursor-not-allowed disabled:opacity-50';

    return [
      base,
      sizes[this.size()],
      variants[this.variant()],
      this.fullWidth() ? 'w-full' : '',
    ]
      .filter(Boolean)
      .join(' ');
  });
}

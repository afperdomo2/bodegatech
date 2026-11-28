import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';

export type SkeletonVariant = 'text' | 'block' | 'circle';
export type SkeletonAnimation = 'shimmer' | 'pulse' | 'none';

/**
 * Placeholder que preserva el layout mientras los datos cargan.
 *
 * Renderiza barras `aria-hidden` (el estado se anuncia desde el contenedor
 * padre con `aria-busy`), así que no debe usarse como único indicador
 * accesible de carga.
 */
@Component({
  selector: 'bt-skeleton',
  standalone: true,
  imports: [],
  templateUrl: './skeleton.html',
  styleUrl: './skeleton.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Skeleton {
  variant = input<SkeletonVariant>('block');
  /** Ancho CSS de cada barra (ej. `70%`, `8rem`). */
  width = input<string>('100%');
  /** Alto CSS; si se omite, se deriva de `variant`. */
  height = input<string>('');
  /** Solo aplica a `variant="text"`: apila N líneas, la última al 60%. */
  lines = input<number>(1);
  animation = input<SkeletonAnimation>('shimmer');

  protected readonly bars = computed(() =>
    Array.from({ length: Math.max(1, this.lines()) }, (_, index) => index),
  );

  protected widthFor(index: number): string {
    if (this.lines() <= 1) {
      return this.width();
    }
    return index === this.lines() - 1 ? '60%' : this.width();
  }

  protected heightFor(): string {
    if (this.height()) {
      return this.height();
    }
    switch (this.variant()) {
      case 'text':
        return '0.75rem';
      case 'circle':
        return '2.5rem';
      default:
        return '1rem';
    }
  }

  protected classesFor(): string {
    return `bt-skeleton bt-skeleton--${this.variant()} bt-skeleton--${this.animation()}`;
  }
}

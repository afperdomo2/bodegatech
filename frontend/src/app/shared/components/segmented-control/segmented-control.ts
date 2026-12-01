import { ChangeDetectionStrategy, Component, input, output } from '@angular/core';

export interface SegmentedOption {
  value: string;
  label: string;
  icon?: string;
  count?: number;
}

/**
 * Control segmentado para filtros exclusivos (ej: Todos / Activos / Inactivos).
 * Mantiene el estado en el padre; emite `valueChange` al seleccionar otra opción.
 */
@Component({
  selector: 'bt-segmented-control',
  standalone: true,
  imports: [],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="max-w-full overflow-x-auto">
      <div
        class="inline-flex items-center gap-1 rounded-full bg-surface-container p-1 whitespace-nowrap"
        role="group"
      >
        @for (option of options(); track option.value) {
          <button
            type="button"
            [attr.aria-pressed]="option.value === value()"
            (click)="select(option.value)"
            [class]="
              'inline-flex items-center gap-2 rounded-full px-3 py-1.5 text-sm font-medium transition-colors duration-fast ' +
              (option.value === value()
                ? 'bg-surface-container-lowest text-primary shadow-sm'
                : 'text-on-surface-variant hover:text-on-surface')
            "
          >
            @if (option.icon) {
              <span class="material-symbols-outlined text-lg">{{ option.icon }}</span>
            }
            <span>{{ option.label }}</span>
            @if (option.count !== undefined) {
              <span
                [class]="
                  'rounded-full px-1.5 py-0.5 text-xs ' +
                  (option.value === value()
                    ? 'bg-primary/10 text-primary'
                    : 'bg-surface-container-high text-on-surface-variant')
                "
              >
                {{ option.count }}
              </span>
            }
          </button>
        }
      </div>
    </div>
  `,
})
export class SegmentedControl {
  options = input<SegmentedOption[]>([]);
  value = input<string>('');
  valueChange = output<string>();

  select(value: string): void {
    if (value !== this.value()) {
      this.valueChange.emit(value);
    }
  }
}

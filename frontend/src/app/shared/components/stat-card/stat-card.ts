import { Component, computed, input } from '@angular/core';

export type StatCardTrendTone = 'auto' | 'positive' | 'negative' | 'neutral';

@Component({
  selector: 'bt-stat-card',
  standalone: true,
  imports: [],
  templateUrl: './stat-card.html',
  styleUrl: './stat-card.scss',
})
export class StatCard {
  title = input<string>('');
  value = input<string>('');
  trendValue = input<string>('');
  trendIcon = input<'trending_up' | 'trending_down' | 'trending_flat'>('trending_up');
  /**
   * Color de la tendencia. `auto` (por defecto) deriva del icono; úsese
   * `neutral` cuando bajar es bueno, como en rupturas de stock.
   */
  trendTone = input<StatCardTrendTone>('auto');
  icon = input<string>('info');
  variant = input<'primary' | 'secondary' | 'error' | 'warning'>('primary');

  protected readonly trendColor = computed(() => {
    switch (this.trendTone()) {
      case 'positive':
        return 'text-success';
      case 'negative':
        return 'text-error';
      case 'neutral':
        return 'text-surface-500';
      default:
        return this.trendIcon() === 'trending_up'
          ? 'text-success'
          : this.trendIcon() === 'trending_down'
            ? 'text-error'
            : 'text-surface-500';
    }
  });
}

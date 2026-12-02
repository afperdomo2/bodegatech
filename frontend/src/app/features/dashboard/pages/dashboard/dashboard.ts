import type { AfterViewInit, ElementRef, OnDestroy } from '@angular/core';
import {
  ChangeDetectionStrategy,
  Component,
  ViewChild,
  computed,
  effect,
  inject,
} from '@angular/core';
import { Chart } from 'chart.js/auto';
import type { ChartData } from 'chart.js';
import type { MovementType } from '../../../../core/constants/movement-type.constants';
import {
  getMovementTypeOption,
  isStockIncrease,
} from '../../../../core/constants/movement-type.constants';
import { formatDate, formatRelativeDateTime } from '../../../../core/utils/date.utils';
import { PageHeader } from '../../../../shared/components/page-header/page-header';
import { Skeleton } from '../../../../shared/components/skeleton/skeleton';
import { StatCard } from '../../../../shared/components/stat-card/stat-card';
import { Button } from '../../../../shared/components/button/button';
import { AuthService } from '../../../../core/auth/auth.service';
import { DashboardStateService } from '../../state/dashboard-state.service';

interface StatCardView {
  title: string;
  value: string;
  trendValue: string;
  trendIcon: 'trending_up' | 'trending_down' | 'trending_flat';
  icon: string;
  variant: 'primary' | 'secondary' | 'error' | 'warning';
}

interface ActivityView {
  id: string;
  icon: string;
  description: string;
  timestamp: string;
  isEntry: boolean;
}

/** Días por defecto de la serie del gráfico. */
const SERIES_DAYS = 7;

@Component({
  selector: 'bt-dashboard',
  standalone: true,
  imports: [StatCard, PageHeader, Skeleton, Button],
  templateUrl: './dashboard.html',
  styleUrl: './dashboard.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class DashboardComponent implements AfterViewInit, OnDestroy {
  @ViewChild('barChartCanvas') barChartCanvas?: ElementRef<HTMLCanvasElement>;

  protected readonly state = inject(DashboardStateService);
  private readonly auth = inject(AuthService);

  readonly canViewCosts = computed(() => this.auth.can('costs:read'));
  protected readonly cardPlaceholders = computed(() =>
    Array.from({ length: this.canViewCosts() ? 4 : 3 }, (_, index) => index),
  );
  protected readonly seriesDays = SERIES_DAYS;

  private barChart: Chart | null = null;
  private chartData: ChartData<'bar'> | null = null;

  private readonly currencyFormatter = new Intl.NumberFormat('es-CO', {
    style: 'currency',
    currency: 'COP',
    maximumFractionDigits: 0,
  });
  private readonly quantityFormatter = new Intl.NumberFormat('es-CO', {
    maximumFractionDigits: 2,
  });

  /** Tarjetas KPI derivadas del resumen; vacío mientras no hay datos. */
  readonly stats = computed<StatCardView[]>(() => {
    const kpis = this.state.summary()?.kpis;
    if (!kpis) {
      return [];
    }

    const trend = kpis.movementsTrendPct;
    const cards: StatCardView[] = [
      {
        title: 'Alertas de Stock Bajo',
        value: `${this.formatQuantity(kpis.lowStockCount)} items`,
        trendValue: `${this.formatQuantity(kpis.criticalStockCount)} críticos`,
        trendIcon: 'trending_down',
        icon: 'warning',
        variant: 'error',
      },
      {
        title: 'Bodegas Activas',
        value: `${this.formatQuantity(kpis.activeWarehouses)} bodegas`,
        trendValue: `${this.formatQuantity(kpis.inactiveWarehouses)} inactivas`,
        trendIcon: 'trending_flat',
        icon: 'warehouse',
        variant: 'secondary',
      },
      {
        title: 'Movimientos Hoy',
        value: `${this.formatQuantity(kpis.movementsToday)} transacciones`,
        trendValue: `${trend > 0 ? '+' : ''}${this.formatQuantity(trend)}% vs ayer`,
        trendIcon: trend > 0 ? 'trending_up' : trend < 0 ? 'trending_down' : 'trending_flat',
        icon: 'swap_horiz',
        variant: 'primary',
      },
    ];

    if (this.canViewCosts()) {
      cards.unshift({
        title: 'Valor Total de Inventario',
        value: this.formatCurrency(kpis.inventoryValue),
        trendValue: '',
        trendIcon: 'trending_flat',
        icon: 'shopping_cart',
        variant: 'primary',
      });
    }

    return cards;
  });

  /** Actividad reciente con su tono según la dirección del movimiento. */
  readonly activities = computed<ActivityView[]>(() =>
    (this.state.summary()?.recentMovements ?? []).map((movement) => ({
      id: movement.id,
      icon: this.activityIcon(movement.type),
      description: this.activityDescription(movement.type, movement.units, movement.warehouseName),
      timestamp: formatRelativeDateTime(movement.occurredAt),
      isEntry: isStockIncrease(movement.type),
    })),
  );

  constructor() {
    this.state.load(SERIES_DAYS);

    // Sincroniza el gráfico cuando llegan (o cambian) los datos.
    effect(() => {
      this.chartData = this.buildChartData(this.state.summary()?.movementSeries ?? []);
      this.updateChart();
    });
  }

  ngAfterViewInit() {
    this.createChart();
    this.updateChart();
  }

  ngOnDestroy() {
    this.barChart?.destroy();
  }

  protected reload(): void {
    this.state.load(SERIES_DAYS);
  }

  private createChart(): void {
    const ctx = this.barChartCanvas?.nativeElement.getContext('2d');
    if (!ctx) {
      return;
    }

    this.barChart = new Chart(ctx, {
      type: 'bar',
      data: this.chartData ?? { labels: [], datasets: [] },
      options: {
        responsive: true,
        maintainAspectRatio: false,
        plugins: {
          legend: {
            display: true,
            position: 'bottom',
          },
        },
        scales: {
          x: {
            stacked: true,
            grid: { display: false },
          },
          y: {
            stacked: true,
            beginAtZero: true,
            grid: { color: '#e8ebf0' },
          },
        },
      },
    });
  }

  private updateChart(): void {
    if (!this.barChart || !this.chartData) {
      return;
    }
    this.barChart.data = this.chartData;
    this.barChart.update();
  }

  private buildChartData(
    series: { date: string; entries: number; exits: number }[],
  ): ChartData<'bar'> {
    return {
      labels: series.map((day) => formatDate(`${day.date}T00:00:00`)),
      datasets: [
        {
          label: 'Entradas',
          data: series.map((day) => day.entries),
          backgroundColor: '#003527',
          borderRadius: 6,
          stack: 'movimientos',
        },
        {
          label: 'Salidas',
          data: series.map((day) => day.exits),
          backgroundColor: '#9db7a8',
          borderRadius: 6,
          stack: 'movimientos',
        },
      ],
    };
  }

  private activityIcon(type: MovementType): string {
    return getMovementTypeOption(type)?.icon ?? 'swap_horiz';
  }

  private activityDescription(type: MovementType, units: number, warehouseName: string): string {
    const label = getMovementTypeOption(type)?.label ?? type;
    const quantity = `${this.formatQuantity(units)} ${units === 1 ? 'unidad' : 'unidades'}`;
    return `${label}: ${quantity} en ${warehouseName}`;
  }

  private formatCurrency(value: number): string {
    return this.currencyFormatter.format(value ?? 0);
  }

  private formatQuantity(value: number): string {
    return this.quantityFormatter.format(value ?? 0);
  }
}

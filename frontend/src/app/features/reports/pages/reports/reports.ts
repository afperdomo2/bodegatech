import type { AfterViewInit, ElementRef, OnDestroy } from '@angular/core';
import {
  ChangeDetectionStrategy,
  Component,
  ViewChild,
  computed,
  effect,
  inject,
  signal,
} from '@angular/core';
import { Chart } from 'chart.js/auto';
import type { ChartData } from 'chart.js';
import type {
  ReportSeriesPointDto,
  ReportTrend,
} from '../../../../core/models/responses/report.responses';
import { formatDate } from '../../../../core/utils/date.utils';
import { PageHeader } from '../../../../shared/components/page-header/page-header';
import { Skeleton } from '../../../../shared/components/skeleton/skeleton';
import { StatCard } from '../../../../shared/components/stat-card/stat-card';
import type { StatCardTrendTone } from '../../../../shared/components/stat-card/stat-card';
import { ReportStateService } from '../../state/report-state.service';

interface StatCardView {
  title: string;
  value: string;
  trendValue: string;
  trendIcon: 'trending_up' | 'trending_down' | 'trending_flat';
  trendTone: StatCardTrendTone;
  icon: string;
  variant: 'primary' | 'secondary' | 'error' | 'warning';
}

interface TopProductView {
  sku: string;
  name: string;
  units: string;
  trendIcon: string;
  trendColor: string;
}

/** Periodos disponibles en la barra de filtros. */
const RANGES = [
  { days: 7, label: '7 Días' },
  { days: 30, label: '30 Días' },
  { days: 90, label: 'Trimestre' },
] as const;

@Component({
  selector: 'bt-reports',
  standalone: true,
  imports: [StatCard, PageHeader, Skeleton],
  templateUrl: './reports.html',
  styleUrl: './reports.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ReportsComponent implements AfterViewInit, OnDestroy {
  @ViewChild('lineChartCanvas') lineChartCanvas?: ElementRef<HTMLCanvasElement>;

  protected readonly state = inject(ReportStateService);

  protected readonly ranges = RANGES;
  readonly dateRange = signal(30);
  protected readonly cardPlaceholders = [1, 2, 3];

  private lineChart: Chart | null = null;
  private chartData: ChartData<'line'> | null = null;

  private readonly quantityFormatter = new Intl.NumberFormat('es-CO', {
    maximumFractionDigits: 2,
  });

  /** Tarjetas KPI derivadas del reporte. */
  readonly stats = computed<StatCardView[]>(() => {
    const kpis = this.state.summary()?.kpis;
    if (!kpis) {
      return [];
    }

    const incidentsTrend = kpis.stockoutIncidentsTrendPct;
    return [
      {
        title: 'Volumen de Salidas',
        value: `${this.formatQuantity(kpis.exitVolume)} unidades`,
        trendValue: this.formatTrend(kpis.exitVolumeTrendPct),
        trendIcon: this.trendIcon(kpis.exitVolumeTrendPct),
        trendTone: 'auto',
        icon: 'shopping_cart_checkout',
        variant: 'primary',
      },
      {
        title: 'Tasa de Rotación',
        value: `${this.formatQuantity(kpis.turnover)}x`,
        trendValue: '',
        trendIcon: 'trending_flat',
        trendTone: 'neutral',
        icon: 'loop',
        variant: 'primary',
      },
      {
        title: 'Rupturas de Stock',
        value: `${this.formatQuantity(kpis.stockoutIncidents)} incidencias`,
        trendValue: this.formatTrend(incidentsTrend),
        trendIcon: this.trendIcon(incidentsTrend),
        // Menos rupturas es buena noticia: el color no debe seguir al icono.
        trendTone: 'neutral',
        icon: 'warning',
        variant: 'error',
      },
    ];
  });

  /** Ranking de productos con el tono de su tendencia. */
  readonly topProducts = computed<TopProductView[]>(() =>
    (this.state.summary()?.topProducts ?? []).map((product) => ({
      sku: product.sku,
      name: product.name,
      units: `${this.formatQuantity(product.units)} unidades`,
      trendIcon: this.getTrendIcon(product.trend),
      trendColor: this.getTrendColor(product.trend),
    })),
  );

  constructor() {
    this.state.load(this.dateRange());

    // Sincroniza el gráfico cuando llegan (o cambian) los datos.
    effect(() => {
      this.chartData = this.buildChartData(this.state.summary()?.series ?? []);
      this.updateChart();
    });
  }

  ngAfterViewInit() {
    this.createChart();
    this.updateChart();
  }

  ngOnDestroy() {
    this.lineChart?.destroy();
  }

  protected selectRange(days: number): void {
    if (this.dateRange() === days) {
      return;
    }
    this.dateRange.set(days);
    this.state.load(days);
  }

  protected reload(): void {
    this.state.load(this.dateRange());
  }

  getTrendIcon(trend: ReportTrend): string {
    switch (trend) {
      case 'UP':
        return 'trending_up';
      case 'DOWN':
        return 'trending_down';
      default:
        return 'trending_flat';
    }
  }

  getTrendColor(trend: ReportTrend): string {
    switch (trend) {
      case 'UP':
        return 'text-success';
      case 'DOWN':
        return 'text-error';
      default:
        return 'text-surface-500';
    }
  }

  private createChart(): void {
    const ctx = this.lineChartCanvas?.nativeElement.getContext('2d');
    if (!ctx) {
      return;
    }

    this.lineChart = new Chart(ctx, {
      type: 'line',
      data: this.chartData ?? { labels: [], datasets: [] },
      options: {
        responsive: true,
        maintainAspectRatio: false,
        interaction: {
          mode: 'index',
          intersect: false,
        },
        plugins: {
          legend: {
            display: true,
            position: 'top',
            labels: {
              usePointStyle: true,
              padding: 20,
            },
          },
        },
        scales: {
          y: {
            beginAtZero: true,
            grid: { color: '#e8ebf0' },
          },
          x: {
            grid: { display: false },
          },
        },
      },
    });
  }

  private updateChart(): void {
    if (!this.lineChart || !this.chartData) {
      return;
    }
    this.lineChart.data = this.chartData;
    this.lineChart.update();
  }

  private buildChartData(series: ReportSeriesPointDto[]): ChartData<'line'> {
    return {
      labels: series.map((point) => formatDate(`${point.periodStart}T00:00:00`)),
      datasets: [
        {
          label: 'Salidas',
          data: series.map((point) => point.exits),
          borderColor: '#003527',
          backgroundColor: 'rgba(0, 53, 39, 0.05)',
          borderWidth: 2,
          tension: 0.4,
          fill: true,
          pointBackgroundColor: '#003527',
          pointBorderColor: '#ffffff',
          pointBorderWidth: 2,
          pointRadius: 4,
          pointHoverRadius: 6,
        },
        {
          label: 'Entradas',
          data: series.map((point) => point.entries),
          borderColor: '#416656',
          backgroundColor: 'transparent',
          borderWidth: 2,
          borderDash: [5, 5],
          tension: 0.4,
          fill: false,
          pointBackgroundColor: '#416656',
          pointBorderColor: '#ffffff',
          pointBorderWidth: 2,
          pointRadius: 3,
          pointHoverRadius: 5,
        },
      ],
    };
  }

  private trendIcon(value: number): 'trending_up' | 'trending_down' | 'trending_flat' {
    if (value > 0) {
      return 'trending_up';
    }
    return value < 0 ? 'trending_down' : 'trending_flat';
  }

  private formatTrend(value: number): string {
    return `${value > 0 ? '+' : ''}${this.formatQuantity(value)}%`;
  }

  private formatQuantity(value: number): string {
    return this.quantityFormatter.format(value ?? 0);
  }
}

import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { Subject, of, throwError } from 'rxjs';
import { stubCanvasContext } from '../../../../../testing/dom-stubs';
import { appError, dashboardSummary, ok } from '../../../../../testing/fixtures';
import { mockApiService } from '../../../../../testing/mocks';
import { ApiService } from '../../../../core/services/api';
import { AuthService } from '../../../../core/auth/auth.service';
import { DashboardComponent } from './dashboard';

const chartMock = vi.hoisted(() => ({
  constructed: vi.fn(),
  destroy: vi.fn(),
  update: vi.fn(),
}));

vi.mock('chart.js/auto', () => ({
  Chart: class {
    data: unknown;

    constructor(context: unknown, config: { data: unknown }) {
      this.data = config.data;
      chartMock.constructed(context, config);
    }

    destroy(): void {
      chartMock.destroy();
    }

    update(): void {
      chartMock.update(this.data);
    }
  },
}));

describe('DashboardComponent', () => {
  let api: ReturnType<typeof mockApiService>;
  const canViewCosts = signal(true);

  beforeEach(async () => {
    stubCanvasContext();
    chartMock.constructed.mockClear();
    chartMock.destroy.mockClear();
    chartMock.update.mockClear();
    canViewCosts.set(true);

    api = mockApiService();
    api.get.mockReturnValue(of(ok(dashboardSummary())));

    await TestBed.configureTestingModule({
      imports: [DashboardComponent],
      providers: [
        { provide: ApiService, useValue: api },
        {
          provide: AuthService,
          useValue: { can: (permission: string) => permission === 'costs:read' && canViewCosts() },
        },
      ],
    }).compileComponents();
  });

  afterEach(() => {
    vi.restoreAllMocks();
  });

  function setup(): {
    fixture: ReturnType<typeof TestBed.createComponent<DashboardComponent>>;
    component: DashboardComponent;
    element: HTMLElement;
  } {
    const fixture = TestBed.createComponent(DashboardComponent);
    fixture.detectChanges();
    return {
      fixture,
      component: fixture.componentInstance,
      element: fixture.nativeElement as HTMLElement,
    };
  }

  it('renderiza las tarjetas KPI con el resumen del backend', () => {
    const { component, element } = setup();

    expect(api.get).toHaveBeenCalledWith('/dashboard/summary?days=7');
    expect(element.querySelectorAll('bt-stat-card').length).toBe(4);
    expect(element.textContent).toContain('Valor Total de Inventario');
    expect(element.textContent).toContain('Alertas de Stock Bajo');
    expect(element.textContent).toContain('Bodegas Activas');
    expect(element.textContent).toContain('Movimientos Hoy');
    expect(element.textContent).not.toContain('Exportar');

    const stats = component.stats();
    expect(stats.map((stat) => stat.icon)).toEqual([
      'shopping_cart',
      'warning',
      'warehouse',
      'swap_horiz',
    ]);
    expect(stats[1]?.value).toBe('14 items');
    expect(stats[1]?.trendValue).toBe('2 críticos');
    expect(stats[2]?.value).toBe('3 bodegas');
    expect(stats[2]?.trendValue).toBe('2 inactivas');
    expect(stats[3]?.value).toBe('27 transacciones');
    expect(stats[3]?.trendValue).toBe('+8% vs ayer');
  });

  it('oculta el valor del inventario a un rol sin permiso de costos', () => {
    canViewCosts.set(false);
    const { fixture, element } = setup();

    expect(element.querySelectorAll('bt-stat-card').length).toBe(3);
    expect(element.textContent).not.toContain('Valor Total de Inventario');

    fixture.destroy();
  });

  it('formatea el valor del inventario en pesos colombianos', () => {
    const { component } = setup();

    expect(component.stats()[0]?.value).toMatch(/1\.245\.000/);
  });

  it('renderiza la actividad reciente traducida', () => {
    const { component, element } = setup();

    expect(component.activities().length).toBe(2);
    expect(element.textContent).toContain('Entrada por compra: 50 unidades en Bodega Central');
    expect(element.textContent).toContain('Salida por venta: 5 unidades en Bodega Norte');
  });

  it('construye el gráfico y le inyecta la serie del resumen', () => {
    setup();

    expect(chartMock.constructed).toHaveBeenCalledTimes(1);
    const config = chartMock.constructed.mock.calls[0]?.[1] as { type?: string };
    expect(config.type).toBe('bar');

    const lastUpdate = chartMock.update.mock.calls.at(-1)?.[0] as {
      labels: string[];
      datasets: { label: string }[];
    };
    expect(lastUpdate.datasets.map((dataset) => dataset.label)).toEqual(['Entradas', 'Salidas']);
    expect(lastUpdate.datasets).toHaveLength(2);
    expect(lastUpdate.labels).toHaveLength(2);
  });

  it('muestra esqueletos mientras carga el resumen', () => {
    api.get.mockReturnValue(new Subject());

    const { element } = setup();

    expect(element.querySelectorAll('bt-stat-card').length).toBe(0);
    expect(element.querySelectorAll('bt-skeleton').length).toBeGreaterThan(0);
  });

  it('muestra el error y permite reintentar', () => {
    api.get.mockReturnValue(
      throwError(() => appError({ status: 500, message: 'Fallo del servidor' })),
    );

    const { fixture, element } = setup();

    expect(element.querySelector('[role="alert"]')?.textContent).toContain('Fallo del servidor');

    api.get.mockReturnValue(of(ok(dashboardSummary())));
    const refreshButton = element.querySelector('bt-button') as HTMLElement;
    refreshButton.click();
    fixture.detectChanges();

    expect(api.get).toHaveBeenCalledTimes(2);
    expect(element.querySelectorAll('bt-stat-card').length).toBe(4);
  });

  it('no construye el gráfico si el canvas no expone contexto 2D', () => {
    vi.spyOn(HTMLCanvasElement.prototype, 'getContext').mockReturnValue(null);

    setup();

    expect(chartMock.constructed).not.toHaveBeenCalled();
  });

  it('destruye el gráfico cuando se destruye el componente', () => {
    const { fixture } = setup();
    expect(chartMock.destroy).not.toHaveBeenCalled();

    fixture.destroy();

    expect(chartMock.destroy).toHaveBeenCalledTimes(1);
  });
});

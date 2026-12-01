import { TestBed } from '@angular/core/testing';
import { Subject, of, throwError } from 'rxjs';
import { stubCanvasContext } from '../../../../../testing/dom-stubs';
import { appError, ok, reportSummary } from '../../../../../testing/fixtures';
import { mockApiService } from '../../../../../testing/mocks';
import { ApiService } from '../../../../core/services/api';
import { ReportsComponent } from './reports';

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

describe('ReportsComponent', () => {
  let api: ReturnType<typeof mockApiService>;

  beforeEach(async () => {
    stubCanvasContext();
    chartMock.constructed.mockClear();
    chartMock.destroy.mockClear();
    chartMock.update.mockClear();

    api = mockApiService();
    api.get.mockReturnValue(of(ok(reportSummary())));

    await TestBed.configureTestingModule({
      imports: [ReportsComponent],
      providers: [{ provide: ApiService, useValue: api }],
    }).compileComponents();
  });

  afterEach(() => {
    vi.restoreAllMocks();
  });

  function setup(): {
    fixture: ReturnType<typeof TestBed.createComponent<ReportsComponent>>;
    component: ReportsComponent;
    element: HTMLElement;
  } {
    const fixture = TestBed.createComponent(ReportsComponent);
    fixture.detectChanges();
    return {
      fixture,
      component: fixture.componentInstance,
      element: fixture.nativeElement as HTMLElement,
    };
  }

  function rangeButton(element: HTMLElement, label: string): HTMLButtonElement {
    const button = Array.from(element.querySelectorAll('button')).find((candidate) =>
      candidate.textContent?.includes(label),
    );
    return button as HTMLButtonElement;
  }

  it('renderiza los KPI con datos del backend', () => {
    const { component, element } = setup();

    expect(api.get).toHaveBeenCalledWith('/reports/summary?days=30');
    expect(element.querySelectorAll('bt-stat-card').length).toBe(3);
    expect(element.textContent).toContain('Volumen de Salidas');
    expect(element.textContent).toContain('Tasa de Rotación');
    expect(element.textContent).toContain('Rupturas de Stock');

    const stats = component.stats();
    expect(stats[0]?.value).toMatch(/24[.,]?592 unidades/);
    expect(stats[0]?.trendValue).toMatch(/\+12[.,]5%/);
    expect(stats[1]?.value).toMatch(/^4[.,]8x$/);
    expect(stats[2]?.value).toBe('12 incidencias');
    expect(stats[2]?.trendIcon).toBe('trending_down');
    expect(stats[2]?.trendTone).toBe('neutral');
  });

  it('renderiza el ranking con nombre, SKU y unidades', () => {
    const { component, element } = setup();

    expect(component.topProducts().length).toBe(3);
    expect(element.textContent).toContain('PS-400-001');
    expect(element.textContent).toContain('Panel Solar 400W');
    expect(element.textContent).toMatch(/1[.,]?250 unidades/);
    expect(element.textContent).not.toContain('Ver reporte completo');
    expect(element.textContent).not.toContain('Personalizado');
  });

  it('recarga el reporte al cambiar de periodo', () => {
    const { fixture, element } = setup();

    expect(element.querySelectorAll('button[aria-pressed="true"]').length).toBe(1);
    expect(rangeButton(element, '30 Días').getAttribute('aria-pressed')).toBe('true');

    rangeButton(element, '7 Días').click();
    fixture.detectChanges();

    expect(api.get).toHaveBeenLastCalledWith('/reports/summary?days=7');
    expect(rangeButton(element, '7 Días').getAttribute('aria-pressed')).toBe('true');
    expect(element.querySelectorAll('button[aria-pressed="true"]').length).toBe(1);

    rangeButton(element, 'Trimestre').click();
    fixture.detectChanges();

    expect(api.get).toHaveBeenLastCalledWith('/reports/summary?days=90');
  });

  it('no recarga si se pulsa el periodo ya activo', () => {
    const { element } = setup();

    rangeButton(element, '30 Días').click();

    expect(api.get).toHaveBeenCalledTimes(1);
  });

  it('construye el gráfico y le inyecta la serie', () => {
    setup();

    expect(chartMock.constructed).toHaveBeenCalledTimes(1);
    const config = chartMock.constructed.mock.calls[0]?.[1] as { type?: string };
    expect(config.type).toBe('line');

    const lastUpdate = chartMock.update.mock.calls.at(-1)?.[0] as {
      labels: string[];
      datasets: { label: string }[];
    };
    expect(lastUpdate.datasets.map((dataset) => dataset.label)).toEqual(['Salidas', 'Entradas']);
    expect(lastUpdate.labels).toHaveLength(2);
  });

  it('muestra esqueletos mientras carga', () => {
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

    api.get.mockReturnValue(of(ok(reportSummary())));
    (element.querySelector('[role="alert"] button') as HTMLButtonElement).click();
    fixture.detectChanges();

    expect(api.get).toHaveBeenCalledTimes(2);
    expect(element.querySelectorAll('bt-stat-card').length).toBe(3);
  });

  it('muestra un mensaje cuando no hay salidas en el periodo', () => {
    api.get.mockReturnValue(of(ok(reportSummary({ topProducts: [] }))));

    const { element } = setup();

    expect(element.textContent).toContain('Sin salidas registradas en el periodo seleccionado.');
  });

  it('asigna icono y color según la tendencia del producto', () => {
    const { component } = setup();

    expect(component.getTrendIcon('UP')).toBe('trending_up');
    expect(component.getTrendIcon('DOWN')).toBe('trending_down');
    expect(component.getTrendIcon('FLAT')).toBe('trending_flat');
    expect(component.getTrendColor('UP')).toBe('text-success');
    expect(component.getTrendColor('DOWN')).toBe('text-error');
    expect(component.getTrendColor('FLAT')).toBe('text-surface-500');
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

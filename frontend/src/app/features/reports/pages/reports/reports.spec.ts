import { TestBed } from '@angular/core/testing';
import { stubCanvasContext } from '../../../../../testing/dom-stubs';
import { ReportsComponent } from './reports';

const chartMock = vi.hoisted(() => ({
  constructed: vi.fn(),
  destroy: vi.fn(),
  update: vi.fn(),
}));

vi.mock('chart.js/auto', () => ({
  Chart: class {
    constructor(context: unknown, config: unknown) {
      chartMock.constructed(context, config);
    }

    destroy(): void {
      chartMock.destroy();
    }

    update(): void {
      chartMock.update();
    }
  },
}));

describe('ReportsComponent', () => {
  beforeEach(async () => {
    stubCanvasContext();
    chartMock.constructed.mockClear();
    chartMock.destroy.mockClear();
    chartMock.update.mockClear();
    await TestBed.configureTestingModule({ imports: [ReportsComponent] }).compileComponents();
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

  it('renderiza los KPI y los productos con mayor salida', () => {
    const { component, element } = setup();

    expect(element.querySelectorAll('bt-stat-card').length).toBe(3);
    expect(element.textContent).toContain('Volumen de Salidas');
    expect(element.textContent).toContain('Tasa de Rotación');
    expect(component.topProducts().length).toBe(5);
    expect(element.textContent).toContain('PS-400-001');
    expect(element.textContent).toContain('CABLE-MC4-50');
  });

  it('cambia el rango de fechas al pulsar un periodo', () => {
    const { component, element, fixture } = setup();

    expect(component.dateRange()).toBe('30');

    const sevenDays = Array.from(element.querySelectorAll('button')).find((button) =>
      button.textContent?.includes('7 Días'),
    );
    sevenDays?.click();
    fixture.detectChanges();

    expect(component.dateRange()).toBe('7');
    expect(sevenDays?.getAttribute('aria-pressed')).toBe('true');
    expect(element.querySelectorAll('button[aria-pressed="true"]').length).toBe(1);
  });

  it('asigna icono y color según la tendencia del producto', () => {
    const { component } = setup();

    expect(component.getTrendIcon('up')).toBe('trending_up');
    expect(component.getTrendIcon('down')).toBe('trending_down');
    expect(component.getTrendIcon('flat')).toBe('trending_flat');
    expect(component.getTrendColor('up')).toBe('text-success');
    expect(component.getTrendColor('down')).toBe('text-error');
    expect(component.getTrendColor('flat')).toBe('text-surface-500');
  });

  it('construye el gráfico de líneas al inicializar la vista', () => {
    setup();

    expect(chartMock.constructed).toHaveBeenCalledTimes(1);
    const config = chartMock.constructed.mock.calls[0]?.[1] as { type?: string };
    expect(config.type).toBe('line');
  });

  it('no construye el gráfico si el canvas no expone contexto 2D', () => {
    vi.spyOn(HTMLCanvasElement.prototype, 'getContext').mockReturnValue(null);

    setup();

    expect(chartMock.constructed).not.toHaveBeenCalled();
  });

  it('destruye el gráfico cuando se destruye el componente', () => {
    const { fixture } = setup();

    fixture.destroy();

    expect(chartMock.destroy).toHaveBeenCalledTimes(1);
  });
});

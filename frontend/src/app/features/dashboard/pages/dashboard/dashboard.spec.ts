import { TestBed } from '@angular/core/testing';
import { stubCanvasContext } from '../../../../../testing/dom-stubs';
import { DashboardComponent } from './dashboard';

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

describe('DashboardComponent', () => {
  beforeEach(async () => {
    stubCanvasContext();
    chartMock.constructed.mockClear();
    chartMock.destroy.mockClear();
    chartMock.update.mockClear();
    await TestBed.configureTestingModule({ imports: [DashboardComponent] }).compileComponents();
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

  it('renderiza las tarjetas KPI con sus valores', () => {
    const { element } = setup();

    expect(element.querySelectorAll('bt-stat-card').length).toBe(4);
    expect(element.textContent).toContain('Valor Total de Inventario');
    expect(element.textContent).toContain('$1,245,000');
    expect(element.textContent).toContain('Alertas de Stock Bajo');
    expect(element.textContent).toContain('14 items');
  });

  it('renderiza la actividad reciente', () => {
    const { component, element } = setup();

    expect(component.activities().length).toBe(4);
    expect(element.textContent).toContain('Actividad Reciente');
    expect(element.textContent).toContain('Entrada: 50 unidades de Panel Solar 400W');
    expect(element.textContent).toContain('hace 2 horas');
  });

  it('construye el gráfico de barras al inicializar la vista', () => {
    setup();

    expect(chartMock.constructed).toHaveBeenCalledTimes(1);
    const config = chartMock.constructed.mock.calls[0]?.[1] as { type?: string };
    expect(config.type).toBe('bar');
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

  it('asigna colores según el tipo de actividad', () => {
    const { component } = setup();

    expect(component.getActivityIconColor('entrada')).toBe('text-success');
    expect(component.getActivityIconColor('salida')).toBe('text-secondary');
    expect(component.getActivityIconColor('alerta')).toBe('text-error');
    expect(component.getActivityIconColor('otro')).toBe('text-surface-500');
    expect(component.getActivityBgColor('entrada')).toBe('bg-success/10');
    expect(component.getActivityBgColor('salida')).toBe('bg-secondary/10');
    expect(component.getActivityBgColor('alerta')).toBe('bg-error/10');
    expect(component.getActivityBgColor('otro')).toBe('bg-surface-100');
  });
});

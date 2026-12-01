import { TestBed } from '@angular/core/testing';
import { ToastComponent } from './toast';
import { ToastService } from '../../services/toast.service';

describe('ToastComponent', () => {
  beforeEach(async () => {
    vi.useFakeTimers();
    await TestBed.configureTestingModule({ imports: [ToastComponent] }).compileComponents();
  });

  afterEach(() => {
    vi.useRealTimers();
  });

  function setup() {
    const fixture = TestBed.createComponent(ToastComponent);
    const service = TestBed.inject(ToastService);
    fixture.detectChanges();
    const element = fixture.nativeElement as HTMLElement;
    return { fixture, service, element };
  }

  it('renderiza mensaje e icono según el tipo', () => {
    const { fixture, service, element } = setup();
    service.success('Producto guardado');
    service.error('No se pudo guardar');
    fixture.detectChanges();

    const alerts = Array.from(element.querySelectorAll('[role="alert"]'));
    expect(alerts.length).toBe(2);
    expect(alerts[0].textContent).toContain('Producto guardado');
    expect(alerts[0].querySelector('.material-symbols-outlined')?.textContent?.trim()).toBe(
      'check_circle',
    );
    expect(alerts[1].textContent).toContain('No se pudo guardar');
    expect(alerts[1].querySelector('.material-symbols-outlined')?.textContent?.trim()).toBe(
      'error',
    );
  });

  it('aplica las clases de color por tipo', () => {
    const { fixture, service, element } = setup();
    service.success('Éxito');
    service.warning('Advertencia');
    fixture.detectChanges();

    const alerts = Array.from(element.querySelectorAll('[role="alert"]')) as HTMLElement[];
    expect(alerts[0].classList.contains('bg-[#1a6b3f]')).toBe(true);
    expect(alerts[0].classList.contains('w-[22rem]')).toBe(true);
    expect(alerts[1].classList.contains('bg-[#b45309]')).toBe(true);
  });

  it('descarta una notificación al pulsar su botón', () => {
    const { fixture, service, element } = setup();
    service.info('Primera');
    service.info('Segunda');
    fixture.detectChanges();

    const dismiss = element.querySelector(
      'button[aria-label="Cerrar notificación"]',
    ) as HTMLButtonElement;
    dismiss.click();
    fixture.detectChanges();

    const alerts = Array.from(element.querySelectorAll('[role="alert"]'));
    expect(alerts.length).toBe(1);
    expect(alerts[0].textContent).toContain('Segunda');
  });

  it('se descarta automáticamente al cumplirse su duración', () => {
    const { fixture, service, element } = setup();
    service.show('Temporal', 'info', 1500);
    fixture.detectChanges();
    expect(element.querySelectorAll('[role="alert"]').length).toBe(1);

    vi.advanceTimersByTime(1499);
    fixture.detectChanges();
    expect(element.querySelectorAll('[role="alert"]').length).toBe(1);

    vi.advanceTimersByTime(1);
    fixture.detectChanges();
    expect(element.querySelectorAll('[role="alert"]').length).toBe(0);
  });
});

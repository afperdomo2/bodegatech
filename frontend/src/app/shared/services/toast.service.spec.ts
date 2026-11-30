import { TestBed } from '@angular/core/testing';
import { ToastService } from './toast.service';

describe('ToastService', () => {
  let service: ToastService;

  beforeEach(() => {
    vi.useFakeTimers();
    TestBed.configureTestingModule({ providers: [ToastService] });
    service = TestBed.inject(ToastService);
  });

  afterEach(() => {
    vi.useRealTimers();
  });

  it('success y error usan sus duraciones por defecto', () => {
    service.success('Guardado');
    service.error('Falló');

    expect(service.toasts()).toHaveLength(2);
    expect(service.toasts()[0]).toMatchObject({
      type: 'success',
      message: 'Guardado',
      duration: 4000,
    });
    expect(service.toasts()[1]).toMatchObject({
      type: 'error',
      message: 'Falló',
      duration: 5000,
    });
  });

  it('warning e info usan 4000 por defecto', () => {
    service.warning('Cuidado');
    service.info('Dato');

    expect(service.toasts().map((toast) => [toast.type, toast.duration])).toEqual([
      ['warning', 4000],
      ['info', 4000],
    ]);
  });

  it('show aplica tipo info y 4000 cuando no se indican', () => {
    service.show('Mensaje genérico');

    expect(service.toasts()).toEqual([
      expect.objectContaining({ type: 'info', message: 'Mensaje genérico', duration: 4000 }),
    ]);
  });

  it('show permite personalizar tipo y duración', () => {
    service.show('Personalizado', 'warning', 1500);

    expect(service.toasts()).toEqual([
      expect.objectContaining({ type: 'warning', message: 'Personalizado', duration: 1500 }),
    ]);
  });

  it('encola varios toasts con ids únicos', () => {
    service.success('Uno');
    service.success('Dos');

    const toasts = service.toasts();
    expect(toasts).toHaveLength(2);
    expect(toasts[0].message).toBe('Uno');
    expect(toasts[1].message).toBe('Dos');
    expect(new Set(toasts.map((toast) => toast.id)).size).toBe(2);
  });

  it('dismiss elimina solo el toast indicado', () => {
    service.success('Uno');
    service.success('Dos');
    const [first] = service.toasts();

    service.dismiss(first.id);

    expect(service.toasts()).toHaveLength(1);
    expect(service.toasts()[0].message).toBe('Dos');
  });

  it('clear vacía la cola', () => {
    service.success('Uno');
    service.error('Dos');

    service.clear();

    expect(service.toasts()).toEqual([]);
  });

  it('cada toast se descarta automáticamente al cumplir su duración', () => {
    service.success('Corto', 1000);
    service.error('Largo');

    vi.advanceTimersByTime(1000);

    expect(service.toasts()).toHaveLength(1);
    expect(service.toasts()[0].message).toBe('Largo');

    vi.advanceTimersByTime(3999);
    expect(service.toasts()).toHaveLength(1);

    vi.advanceTimersByTime(1);
    expect(service.toasts()).toEqual([]);
  });
});

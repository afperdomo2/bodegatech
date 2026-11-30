import { Component, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { SegmentedControl } from './segmented-control';
import type { SegmentedOption } from './segmented-control';

const OPTIONS: SegmentedOption[] = [
  { value: 'all', label: 'Todos', count: 12 },
  { value: 'active', label: 'Activos', count: 9, icon: 'check_circle' },
  { value: 'inactive', label: 'Inactivos', count: 3 },
];

@Component({
  standalone: true,
  imports: [SegmentedControl],
  template: `
    <bt-segmented-control
      [options]="options"
      [value]="value()"
      (valueChange)="onChange($event)" />
  `,
})
class Host {
  options = OPTIONS;
  value = signal('all');
  changes: string[] = [];

  onChange(value: string): void {
    this.changes.push(value);
    this.value.set(value);
  }
}

describe('SegmentedControl', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({ imports: [Host] }).compileComponents();
  });

  function setup() {
    const fixture = TestBed.createComponent(Host);
    fixture.detectChanges();
    const element = fixture.nativeElement as HTMLElement;
    return { fixture, host: fixture.componentInstance, element };
  }

  function buttons(element: HTMLElement): HTMLButtonElement[] {
    return Array.from(element.querySelectorAll('button')) as HTMLButtonElement[];
  }

  it('emite el nuevo valor al seleccionar otra opción', () => {
    const { fixture, host, element } = setup();

    buttons(element)[1].click();
    fixture.detectChanges();

    expect(host.changes).toEqual(['active']);
  });

  it('no emite al pulsar la opción ya activa', () => {
    const { fixture, host, element } = setup();

    buttons(element)[0].click();
    fixture.detectChanges();

    expect(host.changes).toEqual([]);
  });

  it('marca el estado activo con aria-pressed', () => {
    const { fixture, host, element } = setup();

    expect(buttons(element)[0].getAttribute('aria-pressed')).toBe('true');
    expect(buttons(element)[1].getAttribute('aria-pressed')).toBe('false');

    host.value.set('inactive');
    fixture.detectChanges();

    expect(buttons(element)[0].getAttribute('aria-pressed')).toBe('false');
    expect(buttons(element)[2].getAttribute('aria-pressed')).toBe('true');
  });

  it('renderiza etiquetas, conteos e iconos', () => {
    const { element } = setup();
    const [all, active] = buttons(element);

    expect(all.textContent).toContain('Todos');
    expect(all.textContent).toContain('12');
    expect(active.textContent).toContain('Activos');
    expect(active.querySelector('.material-symbols-outlined')?.textContent?.trim()).toBe(
      'check_circle',
    );
  });
});

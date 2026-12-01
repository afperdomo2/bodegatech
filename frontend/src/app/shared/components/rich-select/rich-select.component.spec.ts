import { Component, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { RichSelectComponent } from './rich-select.component';
import type { RichSelectOption } from './rich-select.component';

const OPTIONS: RichSelectOption[] = [
  { value: 'unit-1', label: 'Unidad', sublabels: ['und'] },
  { value: 'unit-2', label: 'Caja', sublabels: ['cja'] },
  { value: 'unit-3', label: 'Kilogramo', sublabels: ['kg'], badge: 'Base', badgeColor: 'primary' },
];

@Component({
  standalone: true,
  imports: [RichSelectComponent],
  template: `
    <bt-rich-select
      label="Unidad de medida"
      placeholder="Selecciona una unidad"
      [options]="options()"
      [selectedValue]="selected()"
      [disabled]="disabled()"
      [showSearch]="showSearch()"
      [clearable]="true"
      (selectedValueChange)="onChange($event)"
    />
  `,
})
class Host {
  options = signal<RichSelectOption[]>(OPTIONS);
  selected = signal<string | null>(null);
  disabled = signal(false);
  showSearch = signal(true);
  changes: (string | null)[] = [];

  onChange(value: string | null): void {
    this.changes.push(value);
    this.selected.set(value);
  }
}

describe('RichSelectComponent', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({ imports: [Host] }).compileComponents();
  });

  function setup() {
    const fixture = TestBed.createComponent(Host);
    fixture.detectChanges();
    const element = fixture.nativeElement as HTMLElement;
    return { fixture, host: fixture.componentInstance, element };
  }

  function triggerButton(element: HTMLElement): HTMLButtonElement {
    return element.querySelector('button[aria-haspopup]') as HTMLButtonElement;
  }

  function optionButtons(element: HTMLElement): HTMLButtonElement[] {
    return Array.from(element.querySelectorAll('button')).filter(
      (button) => !button.hasAttribute('aria-haspopup'),
    ) as HTMLButtonElement[];
  }

  function openSelect(fixture: ReturnType<typeof setup>['fixture'], element: HTMLElement): void {
    triggerButton(element).click();
    fixture.detectChanges();
  }

  it('abre el panel y actualiza aria-expanded', () => {
    const { fixture, element } = setup();
    const trigger = triggerButton(element);

    expect(trigger.getAttribute('aria-expanded')).toBe('false');
    expect(optionButtons(element).length).toBe(0);

    openSelect(fixture, element);

    expect(trigger.getAttribute('aria-expanded')).toBe('true');
    expect(optionButtons(element).length).toBe(3);
    expect(element.textContent).toContain('Caja');
  });

  it('muestra el buscador cuando showSearch está activo', () => {
    const { fixture, element } = setup();
    openSelect(fixture, element);

    expect(element.querySelector('input[type="text"]')).toBeTruthy();
  });

  it('oculta el buscador cuando showSearch es false', () => {
    const { fixture, host, element } = setup();
    host.showSearch.set(false);
    fixture.detectChanges();
    openSelect(fixture, element);

    expect(element.querySelector('input[type="text"]')).toBeNull();
  });

  it('muestra el estado sin resultados cuando no hay opciones', () => {
    const { fixture, host, element } = setup();
    host.options.set([]);
    fixture.detectChanges();
    openSelect(fixture, element);

    expect(element.textContent).toContain('No se encontraron resultados');
  });

  it('cierra el panel con Escape', () => {
    const { fixture, element } = setup();
    openSelect(fixture, element);

    document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape', bubbles: true }));
    fixture.detectChanges();

    expect(triggerButton(element).getAttribute('aria-expanded')).toBe('false');
    expect(element.textContent).not.toContain('Kilogramo');
  });

  it('cierra el panel al hacer clic fuera del componente', () => {
    const { fixture, element } = setup();
    openSelect(fixture, element);

    document.dispatchEvent(new MouseEvent('click', { bubbles: true }));
    fixture.detectChanges();

    expect(triggerButton(element).getAttribute('aria-expanded')).toBe('false');
  });

  it('emite el valor y cierra al seleccionar una opción', () => {
    const { fixture, host, element } = setup();
    openSelect(fixture, element);

    const option = optionButtons(element).find((button) =>
      button.textContent?.includes('Caja'),
    ) as HTMLButtonElement;
    option.click();
    fixture.detectChanges();

    expect(host.changes).toEqual(['unit-2']);
    expect(triggerButton(element).getAttribute('aria-expanded')).toBe('false');
    expect(triggerButton(element).textContent).toContain('Caja');
  });

  it('limpia la selección sin reabrir el panel', () => {
    const { fixture, host, element } = setup();
    host.selected.set('unit-3');
    fixture.detectChanges();

    const clear = element.querySelector('button[title="Limpiar selección"]') as HTMLButtonElement;
    expect(clear).toBeTruthy();
    clear.click();
    fixture.detectChanges();

    expect(host.changes).toEqual([null]);
    expect(triggerButton(element).getAttribute('aria-expanded')).toBe('false');
    expect(triggerButton(element).textContent).toContain('Selecciona una unidad');
  });

  it('no abre ni emite cuando está deshabilitado', () => {
    const { fixture, host, element } = setup();
    host.disabled.set(true);
    fixture.detectChanges();

    const trigger = triggerButton(element);
    expect(trigger.disabled).toBe(true);
    trigger.click();
    fixture.detectChanges();

    expect(trigger.getAttribute('aria-expanded')).toBe('false');
    expect(host.changes).toEqual([]);
  });

  it('muestra el placeholder cuando no hay valor seleccionado', () => {
    const { element } = setup();
    expect(triggerButton(element).textContent).toContain('Selecciona una unidad');
  });
});

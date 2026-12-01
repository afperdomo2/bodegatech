import { Component, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { SearchInput } from './search-input';

@Component({
  standalone: true,
  imports: [SearchInput],
  template: `
    <bt-search-input
      placeholder="Buscar producto"
      ariaLabel="Buscar productos"
      [debounceMs]="debounceMs()"
      [value]="value()"
      (searchChange)="onSearch($event)"
    />
  `,
})
class Host {
  value = signal('');
  debounceMs = signal(0);
  searches: string[] = [];

  onSearch(value: string): void {
    this.searches.push(value);
    this.value.set(value);
  }
}

describe('SearchInput', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({ imports: [Host] }).compileComponents();
  });

  function setup() {
    const fixture = TestBed.createComponent(Host);
    fixture.detectChanges();
    const element = fixture.nativeElement as HTMLElement;
    const input = element.querySelector('input') as HTMLInputElement;
    return { fixture, host: fixture.componentInstance, element, input };
  }

  it('emite el valor al escribir', () => {
    const { fixture, host, input } = setup();

    input.value = 'laptop';
    input.dispatchEvent(new Event('input'));
    fixture.detectChanges();

    expect(host.searches).toEqual(['laptop']);
    expect(input.value).toBe('laptop');
  });

  it('emite cadena vacía al limpiar el campo', () => {
    const { fixture, host, input } = setup();
    input.value = 'laptop';
    input.dispatchEvent(new Event('input'));
    fixture.detectChanges();

    input.value = '';
    input.dispatchEvent(new Event('input'));
    fixture.detectChanges();

    expect(host.searches).toEqual(['laptop', '']);
  });

  it('refleja el valor del input desde el padre', () => {
    const { fixture, host, input } = setup();

    host.value.set('caja');
    fixture.detectChanges();

    expect(input.value).toBe('caja');
  });

  it('usa el placeholder configurado y el icono de búsqueda', () => {
    const { element, input } = setup();

    expect(input.getAttribute('placeholder')).toBe('Buscar producto');
    expect(element.querySelector('.material-symbols-outlined')?.textContent?.trim()).toBe('search');
  });

  it('expone una etiqueta accesible para lectores de pantalla', () => {
    const { input } = setup();

    expect(input.getAttribute('aria-label')).toBe('Buscar productos');
  });

  it('no muestra el botón de limpiar cuando el campo está vacío', () => {
    const { element } = setup();

    expect(element.querySelector('button[aria-label="Limpiar búsqueda"]')).toBeNull();
  });

  it('limpia el campo al pulsar el botón y devuelve el foco al input', () => {
    const { fixture, host, element, input } = setup();
    input.value = 'laptop';
    input.dispatchEvent(new Event('input'));
    fixture.detectChanges();

    const clearButton = element.querySelector(
      'button[aria-label="Limpiar búsqueda"]',
    ) as HTMLButtonElement;
    clearButton.click();
    fixture.detectChanges();

    expect(host.searches).toEqual(['laptop', '']);
    expect(input.value).toBe('');
    expect(document.activeElement).toBe(input);
  });

  it('espera el debounce configurado antes de emitir', () => {
    const { fixture, host, input } = setup();
    host.debounceMs.set(300);
    fixture.detectChanges();

    vi.useFakeTimers();
    try {
      input.value = 'lap';
      input.dispatchEvent(new Event('input'));
      fixture.detectChanges();
      expect(host.searches).toEqual([]);

      vi.advanceTimersByTime(300);
      expect(host.searches).toEqual(['lap']);
    } finally {
      vi.useRealTimers();
    }
  });

  it('emite de inmediato al pulsar Enter sin esperar el debounce', () => {
    const { fixture, host, input } = setup();
    host.debounceMs.set(300);
    fixture.detectChanges();

    vi.useFakeTimers();
    try {
      input.value = 'laptop';
      input.dispatchEvent(new Event('input'));
      input.dispatchEvent(new KeyboardEvent('keydown', { key: 'Enter' }));

      expect(host.searches).toEqual(['laptop']);
    } finally {
      vi.useRealTimers();
    }
  });

  it('emite de inmediato al salir del campo sin esperar el debounce', () => {
    const { fixture, host, input } = setup();
    host.debounceMs.set(300);
    fixture.detectChanges();

    vi.useFakeTimers();
    try {
      input.value = 'laptop';
      input.dispatchEvent(new Event('input'));
      input.dispatchEvent(new Event('blur'));

      expect(host.searches).toEqual(['laptop']);
    } finally {
      vi.useRealTimers();
    }
  });
});

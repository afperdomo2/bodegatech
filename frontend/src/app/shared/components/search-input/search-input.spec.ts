import { Component, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { SearchInput } from './search-input';

@Component({
  standalone: true,
  imports: [SearchInput],
  template: `
    <bt-search-input
      placeholder="Buscar producto"
      [value]="value()"
      (searchChange)="onSearch($event)" />
  `,
})
class Host {
  value = signal('');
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
});

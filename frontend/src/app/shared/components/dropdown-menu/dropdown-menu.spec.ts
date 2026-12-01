import { Component, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { DropdownMenu } from './dropdown-menu';
import type { DropdownMenuItem } from './dropdown-menu';

const ITEMS: DropdownMenuItem[] = [
  { value: 'name,asc', label: 'Nombre A-Z', icon: 'sort_by_alpha' },
  { value: 'createdAt,desc', label: 'Más recientes' },
];

@Component({
  standalone: true,
  imports: [DropdownMenu],
  template: `
    <bt-dropdown-menu
      label="Ordenar"
      [items]="items"
      [value]="value()"
      (itemSelect)="onSelect($event)"
    />
  `,
})
class Host {
  items = ITEMS;
  value = signal('name,asc');
  selected: string[] = [];

  onSelect(value: string): void {
    this.selected.push(value);
  }
}

describe('DropdownMenu', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({ imports: [Host] }).compileComponents();
  });

  function setup() {
    const fixture = TestBed.createComponent(Host);
    fixture.detectChanges();
    const element = fixture.nativeElement as HTMLElement;
    return { fixture, host: fixture.componentInstance, element };
  }

  function trigger(element: HTMLElement): HTMLButtonElement {
    return element.querySelector('button[aria-haspopup="menu"]') as HTMLButtonElement;
  }

  it('abre y cierra el menú con el botón', () => {
    const { fixture, element } = setup();
    const button = trigger(element);

    expect(button.getAttribute('aria-expanded')).toBe('false');
    expect(element.querySelector('[role="menu"]')).toBeNull();

    button.click();
    fixture.detectChanges();
    expect(button.getAttribute('aria-expanded')).toBe('true');
    expect(element.querySelectorAll('[role="menuitemradio"]').length).toBe(2);

    button.click();
    fixture.detectChanges();
    expect(button.getAttribute('aria-expanded')).toBe('false');
  });

  it('cierra el menú con Escape', () => {
    const { fixture, element } = setup();
    trigger(element).click();
    fixture.detectChanges();

    document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape', bubbles: true }));
    fixture.detectChanges();

    expect(trigger(element).getAttribute('aria-expanded')).toBe('false');
  });

  it('cierra el menú al hacer clic fuera', () => {
    const { fixture, element } = setup();
    trigger(element).click();
    fixture.detectChanges();

    document.dispatchEvent(new MouseEvent('click', { bubbles: true }));
    fixture.detectChanges();

    expect(trigger(element).getAttribute('aria-expanded')).toBe('false');
  });

  it('emite el ítem elegido y cierra el menú', () => {
    const { fixture, host, element } = setup();
    trigger(element).click();
    fixture.detectChanges();

    const items = Array.from(
      element.querySelectorAll('[role="menuitemradio"]'),
    ) as HTMLButtonElement[];
    items[1].click();
    fixture.detectChanges();

    expect(host.selected).toEqual(['createdAt,desc']);
    expect(trigger(element).getAttribute('aria-expanded')).toBe('false');
  });

  it('marca el valor activo con aria-checked y no reemite al elegirlo', () => {
    const { fixture, host, element } = setup();
    trigger(element).click();
    fixture.detectChanges();

    const items = Array.from(
      element.querySelectorAll('[role="menuitemradio"]'),
    ) as HTMLButtonElement[];
    expect(items[0].getAttribute('aria-checked')).toBe('true');
    expect(items[1].getAttribute('aria-checked')).toBe('false');
    expect(items[0].querySelector('.material-symbols-outlined')?.textContent?.trim()).toBe('check');

    items[0].click();
    fixture.detectChanges();

    expect(host.selected).toEqual([]);
    expect(trigger(element).getAttribute('aria-expanded')).toBe('false');
  });
});

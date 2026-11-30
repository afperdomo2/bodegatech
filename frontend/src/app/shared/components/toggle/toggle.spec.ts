import { Component, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { Toggle } from './toggle';

@Component({
  standalone: true,
  imports: [Toggle],
  template: `
    <bt-toggle
      label="Mostrar inactivos"
      icon="visibility"
      [checked]="checked()"
      (checkedChange)="onChange($event)" />
  `,
})
class Host {
  checked = signal(false);
  changes: boolean[] = [];

  onChange(value: boolean): void {
    this.changes.push(value);
    this.checked.set(value);
  }
}

describe('Toggle', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({ imports: [Host] }).compileComponents();
  });

  function setup() {
    const fixture = TestBed.createComponent(Host);
    fixture.detectChanges();
    const element = fixture.nativeElement as HTMLElement;
    const input = element.querySelector('input[type="checkbox"]') as HTMLInputElement;
    return { fixture, host: fixture.componentInstance, element, input };
  }

  it('renderiza etiqueta e icono', () => {
    const { element } = setup();

    expect(element.textContent).toContain('Mostrar inactivos');
    expect(element.querySelector('.material-symbols-outlined')?.textContent?.trim()).toBe(
      'visibility',
    );
  });

  it('refleja el estado checked en el input y en el knob', () => {
    const { fixture, host, element, input } = setup();
    expect(input.checked).toBe(false);

    host.checked.set(true);
    fixture.detectChanges();

    expect(input.checked).toBe(true);
    const knob = element.querySelector(
      'div[class*="bg-surface-200"] span',
    ) as HTMLElement;
    expect(knob.classList.contains('translate-x-5')).toBe(true);
  });

  it('emite el nuevo estado al cambiar el checkbox', () => {
    const { fixture, host, input } = setup();

    input.checked = true;
    input.dispatchEvent(new Event('change'));
    fixture.detectChanges();

    expect(host.changes).toEqual([true]);
  });
});

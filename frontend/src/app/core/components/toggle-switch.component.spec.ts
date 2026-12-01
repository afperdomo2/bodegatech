import { Component, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import type { ComponentFixture } from '@angular/core/testing';
import { ToggleSwitchComponent } from './toggle-switch.component';

@Component({
  standalone: true,
  imports: [ToggleSwitchComponent],
  template: `
    <bt-toggle-switch
      label="Activo"
      [checked]="checked()"
      [disabled]="disabled()"
      (checkedChange)="onChange($event)"
    />
  `,
})
class Host {
  checked = signal(false);
  disabled = signal(false);
  changes: boolean[] = [];

  onChange(value: boolean): void {
    this.changes.push(value);
    this.checked.set(value);
  }
}

describe('ToggleSwitchComponent', () => {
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

  /** `ngModel` sincroniza el checkbox nativo en el siguiente tick. */
  async function flush(fixture: ComponentFixture<Host>): Promise<void> {
    await fixture.whenStable();
    fixture.detectChanges();
  }

  it('refleja el estado checked en el checkbox nativo', async () => {
    const { fixture, host, input } = setup();
    expect(input.checked).toBe(false);

    host.checked.set(true);
    await flush(fixture);

    expect(input.checked).toBe(true);
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('Activo');
  });

  it('emite checkedChange al activar el switch', async () => {
    const { fixture, host, input } = setup();

    input.click();
    await flush(fixture);

    expect(host.changes).toEqual([true]);
    expect(host.checked()).toBe(true);
  });

  it('emite false al desactivar un switch encendido', async () => {
    const { fixture, host, input } = setup();
    host.checked.set(true);
    await flush(fixture);

    input.click();
    await flush(fixture);

    expect(host.changes).toEqual([false]);
    expect(host.checked()).toBe(false);
  });

  it('deshabilita el control y aplica la opacidad cuando disabled es true', async () => {
    const { fixture, host, element, input } = setup();
    host.disabled.set(true);
    await flush(fixture);

    expect(input.disabled).toBe(true);
    const track = element.querySelector('div[class*="rounded-full"]') as HTMLElement;
    expect(track.classList.contains('opacity-50')).toBe(true);

    input.click();
    await flush(fixture);
    expect(host.changes).toEqual([]);
  });
});

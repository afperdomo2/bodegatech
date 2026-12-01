import { Component, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { By } from '@angular/platform-browser';
import { Button } from './button';

@Component({
  standalone: true,
  imports: [Button],
  template: `
    <bt-button
      [loading]="loading()"
      [disabled]="disabled()"
      [loadingLabel]="loadingLabel"
      (click)="clicks = clicks + 1"
    >
      Guardar
    </bt-button>
  `,
})
class Host {
  loading = signal(false);
  disabled = signal(false);
  loadingLabel = 'Guardando...';
  clicks = 0;
}

describe('Button', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({ imports: [Host] }).compileComponents();
  });

  function setup() {
    const fixture = TestBed.createComponent(Host);
    fixture.detectChanges();
    const button = fixture.debugElement.query(By.css('button')).nativeElement as HTMLButtonElement;
    return { fixture, button };
  }

  it('renders the projected label', () => {
    const { button } = setup();
    expect(button.textContent?.trim()).toBe('Guardar');
    expect(button.disabled).toBe(false);
  });

  it('blocks the button and shows feedback while loading', () => {
    const { fixture, button } = setup();
    fixture.componentInstance.loading.set(true);
    fixture.detectChanges();

    expect(button.disabled).toBe(true);
    expect(button.getAttribute('aria-busy')).toBe('true');
    expect(button.textContent).toContain('Guardando...');
    expect(button.querySelector('.bt-button__spinner')).toBeTruthy();
  });

  it('does not emit click while loading or disabled', () => {
    const { fixture } = setup();

    fixture.componentInstance.loading.set(true);
    fixture.detectChanges();
    fixture.nativeElement.querySelector('button').click();
    expect(fixture.componentInstance.clicks).toBe(0);

    fixture.componentInstance.loading.set(false);
    fixture.componentInstance.disabled.set(true);
    fixture.detectChanges();
    fixture.nativeElement.querySelector('button').click();
    expect(fixture.componentInstance.clicks).toBe(0);
  });

  it('emits click when enabled', () => {
    const { fixture, button } = setup();
    button.click();
    expect(fixture.componentInstance.clicks).toBe(1);
  });
});

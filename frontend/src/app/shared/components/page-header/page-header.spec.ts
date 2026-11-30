import { Component, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { PageHeader } from './page-header';

@Component({
  standalone: true,
  imports: [PageHeader],
  template: `
    <bt-page-header [title]="title()" [subtitle]="subtitle()" [compact]="compact()">
      <button type="button">Nuevo</button>
    </bt-page-header>
  `,
})
class Host {
  title = signal('Productos');
  subtitle = signal('Gestión del catálogo');
  compact = signal(false);
}

describe('PageHeader', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({ imports: [Host] }).compileComponents();
  });

  function setup() {
    const fixture = TestBed.createComponent(Host);
    fixture.detectChanges();
    const element = fixture.nativeElement as HTMLElement;
    return { fixture, host: fixture.componentInstance, element };
  }

  it('renderiza título y subtítulo', () => {
    const { element } = setup();

    expect(element.querySelector('h1')?.textContent?.trim()).toBe('Productos');
    expect(element.querySelector('p')?.textContent?.trim()).toBe('Gestión del catálogo');
  });

  it('omite el subtítulo cuando no se informa', () => {
    const { fixture, host, element } = setup();
    host.subtitle.set('');
    fixture.detectChanges();

    expect(element.querySelector('p')).toBeNull();
  });

  it('proyecta acciones y ajusta el margen inferior con compact', () => {
    const { fixture, host, element } = setup();
    const container = element.querySelector('div') as HTMLElement;

    expect(element.querySelector('button')?.textContent).toContain('Nuevo');
    expect(container.classList.contains('mb-8')).toBe(true);

    host.compact.set(true);
    fixture.detectChanges();

    expect(container.classList.contains('mb-0')).toBe(true);
  });
});

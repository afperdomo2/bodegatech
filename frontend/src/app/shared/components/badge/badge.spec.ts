import { TestBed } from '@angular/core/testing';
import { Badge } from './badge';

describe('Badge', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({ imports: [Badge] }).compileComponents();
  });

  function setup() {
    const fixture = TestBed.createComponent(Badge);
    fixture.componentRef.setInput('label', 'Activo');
    fixture.detectChanges();
    const element = fixture.nativeElement as HTMLElement;
    return { fixture, element };
  }

  it('renderiza la etiqueta', () => {
    const { element } = setup();
    expect(element.querySelector('span')?.textContent?.trim()).toBe('Activo');
  });

  it('aplica las clases de la variante success', () => {
    const { fixture, element } = setup();
    fixture.componentRef.setInput('variant', 'success');
    fixture.detectChanges();

    const badge = element.querySelector('span') as HTMLElement;
    expect(badge.classList.contains('bg-success/10')).toBe(true);
    expect(badge.classList.contains('text-success')).toBe(true);
  });

  it('usa el estilo neutro para la variante info por defecto', () => {
    const { element } = setup();

    const badge = element.querySelector('span') as HTMLElement;
    expect(badge.classList.contains('bg-surface-container')).toBe(true);
    expect(badge.classList.contains('text-surface-700')).toBe(true);
  });
});

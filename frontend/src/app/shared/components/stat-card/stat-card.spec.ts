import { TestBed } from '@angular/core/testing';
import { StatCard } from './stat-card';

describe('StatCard', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({ imports: [StatCard] }).compileComponents();
  });

  function setup() {
    const fixture = TestBed.createComponent(StatCard);
    fixture.componentRef.setInput('title', 'Productos activos');
    fixture.componentRef.setInput('value', '18');
    fixture.componentRef.setInput('icon', 'inventory_2');
    fixture.detectChanges();
    const element = fixture.nativeElement as HTMLElement;
    return { fixture, element };
  }

  it('renderiza título, valor e icono', () => {
    const { element } = setup();

    expect(element.querySelector('h3')?.textContent?.trim()).toBe('Productos activos');
    expect(element.textContent).toContain('18');
    expect(element.querySelector('.material-symbols-outlined')?.textContent?.trim()).toBe(
      'inventory_2',
    );
  });

  it('muestra la tendencia con el color según la dirección', () => {
    const { fixture, element } = setup();
    fixture.componentRef.setInput('trendValue', '+12%');
    fixture.componentRef.setInput('trendIcon', 'trending_up');
    fixture.detectChanges();

    const trend = Array.from(element.querySelectorAll('span')).find((span) =>
      span.textContent?.includes('+12%'),
    ) as HTMLElement;
    expect(trend.classList.contains('text-success')).toBe(true);
    expect(trend.textContent).toContain('trending_up');

    fixture.componentRef.setInput('trendIcon', 'trending_down');
    fixture.detectChanges();
    expect(trend.classList.contains('text-error')).toBe(true);
  });

  it('oculta la tendencia cuando no hay valor', () => {
    const { element } = setup();

    expect(element.textContent).not.toContain('trending_up');
    expect(element.querySelectorAll('.material-symbols-outlined').length).toBe(1);
  });

  it('respeta trendTone por encima del icono', () => {
    const { fixture, element } = setup();
    fixture.componentRef.setInput('trendValue', '-14,3%');
    fixture.componentRef.setInput('trendIcon', 'trending_down');
    fixture.componentRef.setInput('trendTone', 'neutral');
    fixture.detectChanges();

    const trend = Array.from(element.querySelectorAll('span')).find((span) =>
      span.textContent?.includes('-14,3%'),
    ) as HTMLElement;
    expect(trend.classList.contains('text-surface-500')).toBe(true);
    expect(trend.classList.contains('text-error')).toBe(false);

    fixture.componentRef.setInput('trendTone', 'negative');
    fixture.detectChanges();
    expect(trend.classList.contains('text-error')).toBe(true);
  });
});

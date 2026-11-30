import { TestBed } from '@angular/core/testing';
import { MovementTypeBadge } from './movement-type-badge';
import { MovementType } from '../../../core/constants/movement-type.constants';

describe('MovementTypeBadge', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({ imports: [MovementTypeBadge] }).compileComponents();
  });

  function setup(type: MovementType) {
    const fixture = TestBed.createComponent(MovementTypeBadge);
    fixture.componentRef.setInput('type', type);
    fixture.detectChanges();
    const element = fixture.nativeElement as HTMLElement;
    return { fixture, element };
  }

  it('renderiza la etiqueta y el icono del tipo de movimiento', () => {
    const { element } = setup(MovementType.PURCHASE_ENTRY);

    expect(element.textContent).toContain('Entrada por compra');
    expect(element.querySelector('.material-symbols-outlined')?.textContent?.trim()).toBe(
      'shopping_cart',
    );
  });

  it('aplica el color del tipo de movimiento', () => {
    const { element } = setup(MovementType.ADJUSTMENT_NEG);
    const badge = element.querySelector('span') as HTMLElement;

    expect(badge.textContent).toContain('Ajuste negativo');
    expect(badge.classList.contains('text-[#ba1a1a]')).toBe(true);
  });

  it('cambia las clases de tamaño entre sm y md', () => {
    const { fixture, element } = setup(MovementType.SALE_EXIT);
    const badge = element.querySelector('span') as HTMLElement;
    expect(badge.classList.contains('text-[11px]')).toBe(true);

    fixture.componentRef.setInput('size', 'md');
    fixture.detectChanges();

    expect(badge.classList.contains('text-xs')).toBe(true);
  });
});

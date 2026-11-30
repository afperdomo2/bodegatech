import { TestBed } from '@angular/core/testing';
import { UnitType } from '../../../../core/constants/unit-type.constants';
import { UnitCreateModalComponent } from './unit-create-modal.component';

describe('UnitCreateModalComponent', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [UnitCreateModalComponent],
    }).compileComponents();
  });

  function setup() {
    const fixture = TestBed.createComponent(UnitCreateModalComponent);
    fixture.detectChanges();
    const viewRef = fixture.componentInstance.templateRef.createEmbeddedView({});
    viewRef.detectChanges();
    const root = viewRef.rootNodes[0] as HTMLElement;
    return { fixture, viewRef, root };
  }

  function textInputs(root: HTMLElement): HTMLInputElement[] {
    return Array.from(
      root.querySelectorAll('input[type="text"]') as NodeListOf<HTMLInputElement>,
    );
  }

  function typeInto(el: HTMLInputElement, value: string): void {
    el.value = value;
    el.dispatchEvent(new Event('input'));
  }

  it('triggerSubmit devuelve false y muestra los errores cuando está vacío', () => {
    const { fixture, viewRef, root } = setup();

    expect(fixture.componentInstance.triggerSubmit()).toBe(false);
    expect(fixture.componentInstance.submitCount()).toBe(1);

    viewRef.detectChanges();
    expect(root.textContent).toContain('El nombre es requerido');
  });

  it('triggerSubmit devuelve la petición cuando es una unidad base válida', () => {
    const { fixture, viewRef, root } = setup();

    const text = textInputs(root);
    typeInto(text[0], 'Kilogramo');
    typeInto(text[1], 'kg');
    const typeSelect = root.querySelector('select') as HTMLSelectElement;
    typeSelect.value = UnitType.MASS;
    typeSelect.dispatchEvent(new Event('change'));
    viewRef.detectChanges();

    const request = fixture.componentInstance.triggerSubmit();
    expect(request).not.toBe(false);
    if (request !== false) {
      expect(request.name).toBe('Kilogramo');
      expect(request.abbreviation).toBe('kg');
      expect(request.type).toBe(UnitType.MASS);
      expect(request.isBaseUnit).toBe(true);
      expect(request.baseUnitId).toBeUndefined();
      expect(request.conversionFactor).toBeUndefined();
    }
  });

  it('reenvía typeChange emitido por el formulario', () => {
    const { fixture, viewRef, root } = setup();
    const emissions: (UnitType | null)[] = [];
    fixture.componentInstance.typeChange.subscribe((value) => emissions.push(value));

    const typeSelect = root.querySelector('select') as HTMLSelectElement;
    typeSelect.value = UnitType.LENGTH;
    typeSelect.dispatchEvent(new Event('change'));
    viewRef.detectChanges();

    expect(emissions.at(-1)).toBe(UnitType.LENGTH);
  });
});

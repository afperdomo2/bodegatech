import { TestBed } from '@angular/core/testing';
import { category, unit } from '../../../../../testing/fixtures';
import { ProductCreateModalComponent } from './product-create-modal.component';

describe('ProductCreateModalComponent', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [ProductCreateModalComponent],
    }).compileComponents();
  });

  function setup() {
    const fixture = TestBed.createComponent(ProductCreateModalComponent);
    fixture.componentRef.setInput('categories', [category()]);
    fixture.componentRef.setInput('units', [unit()]);
    fixture.detectChanges();
    const viewRef = fixture.componentInstance.createModalTemplate.createEmbeddedView({});
    viewRef.detectChanges();
    const root = viewRef.rootNodes[0] as HTMLElement;
    return { fixture, viewRef, root };
  }

  function textInputs(root: HTMLElement): HTMLInputElement[] {
    return Array.from(
      root.querySelectorAll('input[type="text"]') as NodeListOf<HTMLInputElement>,
    );
  }

  function numberInputs(root: HTMLElement): HTMLInputElement[] {
    return Array.from(
      root.querySelectorAll('input[type="number"]') as NodeListOf<HTMLInputElement>,
    );
  }

  function selects(root: HTMLElement): HTMLSelectElement[] {
    return Array.from(root.querySelectorAll('select') as NodeListOf<HTMLSelectElement>);
  }

  function typeInto(el: HTMLInputElement, value: string): void {
    el.value = value;
    el.dispatchEvent(new Event('input'));
  }

  it('muestra el error general dentro de la plantilla', () => {
    const fixture = TestBed.createComponent(ProductCreateModalComponent);
    fixture.componentRef.setInput('generalError', 'No se pudo crear el producto');
    fixture.detectChanges();
    const viewRef = fixture.componentInstance.createModalTemplate.createEmbeddedView({});
    viewRef.detectChanges();
    const root = viewRef.rootNodes[0] as HTMLElement;

    expect(root.textContent).toContain('No se pudo crear el producto');
  });

  it('triggerSubmit devuelve false y marca los errores cuando los valores están vacíos', () => {
    const { fixture, viewRef, root } = setup();

    expect(fixture.componentInstance.triggerSubmit()).toBe(false);
    expect(fixture.componentInstance.submitCount()).toBe(1);

    viewRef.detectChanges();
    expect(root.textContent).toContain('El nombre es requerido');
  });

  it('triggerSubmit devuelve la petición cuando el formulario es válido', () => {
    const { fixture, viewRef, root } = setup();

    typeInto(textInputs(root)[0], 'Arroz Integral');
    const prices = numberInputs(root);
    typeInto(prices[0], '1500');
    typeInto(prices[1], '1200');
    const selectsEl = selects(root);
    selectsEl[0].value = category().id;
    selectsEl[0].dispatchEvent(new Event('change'));
    selectsEl[1].value = unit().id;
    selectsEl[1].dispatchEvent(new Event('change'));
    viewRef.detectChanges();

    const request = fixture.componentInstance.triggerSubmit();
    expect(request).not.toBe(false);
    if (request !== false) {
      expect(request.name).toBe('Arroz Integral');
      expect(request.salePrice).toBe(1500);
      expect(request.costPrice).toBe(1200);
      expect(request.categoryId).toBe(category().id);
      expect(request.unitId).toBe(unit().id);
    }
  });

  it('reset limpia el contador de envíos y los valores actuales', () => {
    const { fixture } = setup();
    fixture.componentInstance.triggerSubmit();

    fixture.componentInstance.reset();

    expect(fixture.componentInstance.submitCount()).toBe(0);
    expect(fixture.componentInstance.currentValues().name).toBe('');
  });
});

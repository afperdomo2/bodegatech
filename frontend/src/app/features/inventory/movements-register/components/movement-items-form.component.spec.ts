import { TestBed } from '@angular/core/testing';
import { By } from '@angular/platform-browser';
import type { RichSelectOption } from '../../../../shared/components/rich-select/rich-select.component';
import { MovementItemsFormComponent } from './movement-items-form.component';

const PRODUCTS: RichSelectOption[] = [
  { value: 'prod-1', label: 'Laptop Lenovo ThinkPad' },
  { value: 'prod-2', label: 'Monitor Samsung 24' },
];

describe('MovementItemsFormComponent', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [MovementItemsFormComponent],
    }).compileComponents();
  });

  function create() {
    const fixture = TestBed.createComponent(MovementItemsFormComponent);
    fixture.componentRef.setInput('products', PRODUCTS);
    return fixture;
  }

  function quantityInputs(fixture: ReturnType<typeof create>): HTMLInputElement[] {
    return Array.from(
      fixture.nativeElement.querySelectorAll(
        'input[type="number"]',
      ) as NodeListOf<HTMLInputElement>,
    );
  }

  function deleteButtons(fixture: ReturnType<typeof create>): HTMLButtonElement[] {
    return Array.from(
      fixture.nativeElement.querySelectorAll(
        'button[title="Eliminar"]',
      ) as NodeListOf<HTMLButtonElement>,
    );
  }

  function addButton(fixture: ReturnType<typeof create>): HTMLButtonElement {
    const buttons = Array.from(
      fixture.nativeElement.querySelectorAll('button') as NodeListOf<HTMLButtonElement>,
    );
    const button = buttons.find((b) => b.textContent?.includes('Agregar Producto'));
    if (!button) throw new Error('No se encontró el botón Agregar Producto');
    return button;
  }

  function selectProduct(fixture: ReturnType<typeof create>, index: number, value: string): void {
    const selects = fixture.debugElement.queryAll(By.css('bt-rich-select'));
    selects[index].triggerEventHandler('selectedValueChange', value);
  }

  it('emite los ítems vacíos y marca errores al iniciar', () => {
    const fixture = create();
    const items: unknown[] = [];
    const errors: boolean[] = [];
    fixture.componentInstance.itemsChange.subscribe((value) => items.push(value));
    fixture.componentInstance.hasErrors.subscribe((value) => errors.push(value));
    fixture.detectChanges();

    expect(items.at(-1)).toEqual([]);
    expect(errors.at(-1)).toBe(true);
  });

  it('muestra un ítem inicial en el contador', () => {
    const fixture = create();
    fixture.detectChanges();

    expect(quantityInputs(fixture).length).toBe(1);
    expect(fixture.nativeElement.textContent).toContain('1 item(s)');
    expect(fixture.nativeElement.textContent).toContain('Total de ítems:');
  });

  it('agrega un ítem con el botón Agregar Producto', () => {
    const fixture = create();
    fixture.detectChanges();

    addButton(fixture).click();
    fixture.detectChanges();

    expect(quantityInputs(fixture).length).toBe(2);
    expect(fixture.nativeElement.textContent).toContain('2 item(s)');
  });

  it('no permite eliminar el único ítem', () => {
    const fixture = create();
    fixture.detectChanges();

    expect(deleteButtons(fixture)[0].disabled).toBe(true);
  });

  it('elimina un ítem cuando hay más de uno', () => {
    const fixture = create();
    fixture.detectChanges();

    addButton(fixture).click();
    fixture.detectChanges();
    deleteButtons(fixture)[0].click();
    fixture.detectChanges();

    expect(quantityInputs(fixture).length).toBe(1);
  });

  it('emite los ítems válidos al seleccionar producto y cantidad', () => {
    const fixture = create();
    const items: { productId: string; quantity: number }[][] = [];
    const errors: boolean[] = [];
    fixture.componentInstance.itemsChange.subscribe((value) => items.push(value));
    fixture.componentInstance.hasErrors.subscribe((value) => errors.push(value));
    fixture.detectChanges();

    const quantity = quantityInputs(fixture)[0];
    quantity.value = '3.5';
    quantity.dispatchEvent(new Event('input'));
    selectProduct(fixture, 0, 'prod-1');
    fixture.detectChanges();

    expect(items.at(-1)).toEqual([{ productId: 'prod-1', quantity: 3.5 }]);
    expect(errors.at(-1)).toBe(false);
  });

  it('muestra una advertencia cuando el producto está repetido', () => {
    const fixture = create();
    fixture.detectChanges();

    addButton(fixture).click();
    fixture.detectChanges();
    selectProduct(fixture, 0, 'prod-1');
    selectProduct(fixture, 1, 'prod-1');
    fixture.detectChanges();

    const text = fixture.nativeElement.textContent as string;
    expect(text).toContain('Los siguientes productos están repetidos:');
    expect(text).toContain('Laptop Lenovo ThinkPad');
  });

  it('getItems devuelve solo los ítems completos y resetTrigger los reinicia', () => {
    const fixture = create();
    fixture.detectChanges();

    selectProduct(fixture, 0, 'prod-2');
    fixture.detectChanges();
    const quantity = quantityInputs(fixture)[0];
    quantity.value = '2';
    quantity.dispatchEvent(new Event('input'));
    fixture.detectChanges();

    expect(fixture.componentInstance.getItems()).toEqual([{ productId: 'prod-2', quantity: 2 }]);

    fixture.componentRef.setInput('resetTrigger', 1);
    fixture.detectChanges();

    expect(quantityInputs(fixture).length).toBe(1);
    expect(fixture.componentInstance.getItems()).toEqual([]);
  });
});

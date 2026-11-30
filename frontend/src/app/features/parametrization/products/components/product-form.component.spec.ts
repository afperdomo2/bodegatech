import { TestBed } from '@angular/core/testing';
import { ProductFormComponent } from './product-form.component';
import { category, productDetail, unit } from '../../../../../testing/fixtures';

describe('ProductFormComponent', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [ProductFormComponent],
    }).compileComponents();
  });

  function create() {
    return TestBed.createComponent(ProductFormComponent);
  }

  function typeInto(el: HTMLInputElement | HTMLTextAreaElement, value: string): void {
    el.value = value;
    el.dispatchEvent(new Event('input'));
  }

  function firstNumberOf(fixture: ReturnType<typeof create>): HTMLInputElement {
    return fixture.nativeElement.querySelector('input[type="number"]') as HTMLInputElement;
  }

  function firstNameOf(fixture: ReturnType<typeof create>): HTMLInputElement {
    return fixture.nativeElement.querySelector('input[type="text"]') as HTMLInputElement;
  }

  it('no muestra errores de validación antes de interactuar', () => {
    const fixture = create();
    fixture.detectChanges();

    expect(fixture.nativeElement.querySelectorAll('p.text-error').length).toBe(0);
  });

  it('muestra los errores de los campos obligatorios al disparar submitTrigger', () => {
    const fixture = create();
    fixture.componentRef.setInput('submitTrigger', 1);
    fixture.detectChanges();

    const text = fixture.nativeElement.textContent as string;
    expect(text).toContain('El nombre es requerido');
    expect(text).toContain('El precio de venta es requerido');
    expect(text).toContain('El precio de costo es requerido');
    expect(text).toContain('La categoría es requerida');
    expect(text).toContain('La unidad de medida es requerida');
  });

  it('valida la longitud mínima del nombre al perder el foco', () => {
    const fixture = create();
    fixture.detectChanges();

    const name = firstNameOf(fixture);
    typeInto(name, 'A');
    name.dispatchEvent(new Event('blur'));
    fixture.detectChanges();

    expect(fixture.nativeElement.textContent).toContain(
      'El nombre debe tener al menos 2 caracteres',
    );
  });

  it('valida que el precio de venta sea mayor a 0', () => {
    const fixture = create();
    fixture.detectChanges();

    const price = firstNumberOf(fixture);
    typeInto(price, '-5');
    price.dispatchEvent(new Event('blur'));
    fixture.detectChanges();

    expect(fixture.nativeElement.textContent).toContain('El precio debe ser mayor a 0');
  });

  it('en modo edición muestra el SKU como solo lectura', async () => {
    const fixture = create();
    fixture.componentRef.setInput('isEditMode', true);
    fixture.componentRef.setInput('formValues', {
      name: 'Laptop',
      description: 'Equipo',
      salePrice: 1000,
      costPrice: 800,
      categoryId: 'cat-1',
      unitId: 'unit-1',
      supplierId: null,
      minStock: 1,
      maxStock: 10,
      sku: 'LAP-ELE-0001',
      barcode: null,
    });
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();

    const sku = fixture.nativeElement.querySelector('input[readonly]') as HTMLInputElement;
    expect(sku).toBeTruthy();
    expect(sku.value).toBe('LAP-ELE-0001');
    expect(sku.classList).toContain('cursor-not-allowed');
  });

  it('muestra los errores de backend por campo', () => {
    const fixture = create();
    fixture.componentRef.setInput('fieldErrors', {
      name: 'Ya existe un producto con ese nombre',
      sku: 'El SKU no tiene un formato válido',
    });
    fixture.componentRef.setInput('isEditMode', true);
    fixture.detectChanges();

    const text = fixture.nativeElement.textContent as string;
    expect(text).toContain('Ya existe un producto con ese nombre');
    expect(text).toContain('El SKU no tiene un formato válido');
  });

  it('emite formChange al modificar un campo', () => {
    const fixture = create();
    const emissions: ReturnType<ProductFormComponent['getFormValues']>[] = [];
    fixture.componentInstance.formChange.subscribe((values) => {
      emissions.push(values);
    });
    fixture.detectChanges();

    typeInto(firstNameOf(fixture), 'Arroz Integral');
    fixture.detectChanges();

    expect(emissions.at(-1)?.name).toBe('Arroz Integral');
  });

  it('getFormValues incluye sku e isActive en modo edición', () => {
    const fixture = create();
    fixture.componentRef.setInput('isEditMode', true);
    fixture.componentRef.setInput('formValues', {
      name: 'Laptop',
      description: 'Equipo',
      salePrice: 1000,
      costPrice: 800,
      categoryId: category().id,
      unitId: unit().id,
      supplierId: null,
      minStock: 1,
      maxStock: 10,
      sku: 'LAP-ELE-0001',
      barcode: null,
    });
    fixture.componentRef.setInput('detailedProduct', productDetail({ isActive: false }));
    fixture.detectChanges();

    const values = fixture.componentInstance.getFormValues();
    expect(values.sku).toBe('LAP-ELE-0001');
    expect(values.isActive).toBe(false);
  });
});

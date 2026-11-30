import { TestBed } from '@angular/core/testing';
import { warehouse } from '../../../../../testing/fixtures';
import { WarehouseFormComponent } from './warehouse-form.component';

describe('WarehouseFormComponent', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [WarehouseFormComponent],
    }).compileComponents();
  });

  function create() {
    return TestBed.createComponent(WarehouseFormComponent);
  }

  function firstInput(fixture: ReturnType<typeof create>): HTMLInputElement {
    return fixture.nativeElement.querySelector('input[type="text"]') as HTMLInputElement;
  }

  function typeInto(el: HTMLInputElement, value: string): void {
    el.value = value;
    el.dispatchEvent(new Event('input'));
  }

  it('emite formChange al modificar un campo', () => {
    const fixture = create();
    const emissions: ReturnType<WarehouseFormComponent['getFormValues']>[] = [];
    fixture.componentInstance.formChange.subscribe((values) => emissions.push(values));
    fixture.detectChanges();

    typeInto(firstInput(fixture), 'Bodega Sur');
    fixture.detectChanges();

    expect(emissions.at(-1)?.name).toBe('Bodega Sur');
  });

  it('muestra los errores de los campos obligatorios al disparar submitTrigger', () => {
    const fixture = create();
    fixture.componentRef.setInput('submitTrigger', 1);
    fixture.detectChanges();
    fixture.detectChanges();

    const text = fixture.nativeElement.textContent as string;
    expect(text).toContain('El nombre es requerido');
    expect(text).toContain('El código es requerido');
    expect(text).toContain('La descripción es requerida');
    expect(text).not.toContain('La ubicación es requerida');
  });

  it('muestra los errores de backend por campo', () => {
    const fixture = create();
    fixture.componentRef.setInput('fieldErrors', {
      name: 'Ya existe una bodega con ese nombre',
      code: 'El código ya está registrado',
    });
    fixture.detectChanges();

    const text = fixture.nativeElement.textContent as string;
    expect(text).toContain('Ya existe una bodega con ese nombre');
    expect(text).toContain('El código ya está registrado');
  });

  it('en modo edición carga la bodega y expone isActive', () => {
    const fixture = create();
    fixture.componentRef.setInput('isEditMode', true);
    fixture.componentRef.setInput('detailedWarehouse', warehouse({ isActive: false }));
    fixture.detectChanges();

    const values = fixture.componentInstance.getFormValues();
    expect(values.name).toBe('Bodega principal');
    expect(values.code).toBe('BOD-01');
    expect(values.isActive).toBe(false);
    expect(fixture.nativeElement.textContent).toContain('Bodega activa');
  });

  it('reset limpia los valores y los errores', () => {
    const fixture = create();
    fixture.componentRef.setInput('submitTrigger', 1);
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('El nombre es requerido');

    fixture.componentInstance.reset();
    fixture.detectChanges();

    const values = fixture.componentInstance.getFormValues();
    expect(values.name).toBe('');
    expect(values.code).toBe('');
    expect(fixture.nativeElement.textContent).not.toContain('El nombre es requerido');
  });
});

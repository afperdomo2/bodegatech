import { TestBed } from '@angular/core/testing';
import { supplier } from '../../../../../testing/fixtures';
import { SupplierFormComponent } from './supplier-form.component';

describe('SupplierFormComponent', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [SupplierFormComponent],
    }).compileComponents();
  });

  function create() {
    return TestBed.createComponent(SupplierFormComponent);
  }

  function inputOfType(fixture: ReturnType<typeof create>, type: string): HTMLInputElement {
    return fixture.nativeElement.querySelector(`input[type="${type}"]`) as HTMLInputElement;
  }

  function typeInto(el: HTMLInputElement, value: string): void {
    el.value = value;
    el.dispatchEvent(new Event('input'));
  }

  it('emite formChange al modificar un campo', () => {
    const fixture = create();
    const emissions: ReturnType<SupplierFormComponent['getFormValues']>[] = [];
    fixture.componentInstance.formChange.subscribe((values) => emissions.push(values));
    fixture.detectChanges();

    typeInto(inputOfType(fixture, 'text'), 'Distribuidora Andina');
    fixture.detectChanges();

    expect(emissions.at(-1)?.name).toBe('Distribuidora Andina');
  });

  it('muestra los errores de los campos obligatorios al disparar submitTrigger', () => {
    const fixture = create();
    fixture.componentRef.setInput('submitTrigger', 1);
    fixture.detectChanges();
    fixture.detectChanges();

    const text = fixture.nativeElement.textContent as string;
    expect(text).toContain('El nombre es requerido');
    expect(text).toContain('El NIT es requerido');
    expect(text).toContain('El nombre de contacto es requerido');
    expect(text).toContain('El email es requerido');
    expect(text).toContain('El teléfono es requerido');
    expect(text).toContain('La dirección es requerida');
  });

  it('valida el formato del email al perder el foco', () => {
    const fixture = create();
    fixture.detectChanges();

    const email = inputOfType(fixture, 'email');
    typeInto(email, 'correo-invalido');
    email.dispatchEvent(new Event('blur'));
    fixture.detectChanges();

    expect(fixture.nativeElement.textContent).toContain('El email no es válido');
  });

  it('en modo edición carga el proveedor y expone isActive', () => {
    const fixture = create();
    fixture.componentRef.setInput('isEditMode', true);
    fixture.componentRef.setInput('detailedSupplier', supplier({ isActive: false }));
    fixture.detectChanges();

    const values = fixture.componentInstance.getFormValues();
    expect(values.name).toBe('Distribuidora Andina');
    expect(values.isActive).toBe(false);
    expect(fixture.nativeElement.textContent).toContain('Proveedor activo');
  });

  it('muestra los errores de backend por campo', () => {
    const fixture = create();
    fixture.componentRef.setInput('fieldErrors', {
      name: 'Ya existe un proveedor con ese nombre',
      nit: 'El NIT ya está registrado',
    });
    fixture.detectChanges();

    const text = fixture.nativeElement.textContent as string;
    expect(text).toContain('Ya existe un proveedor con ese nombre');
    expect(text).toContain('El NIT ya está registrado');
  });
});

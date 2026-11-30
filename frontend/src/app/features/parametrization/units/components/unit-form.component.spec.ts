import { TestBed } from '@angular/core/testing';
import { UnitType } from '../../../../core/constants/unit-type.constants';
import { UnitFormComponent } from './unit-form.component';

describe('UnitFormComponent', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [UnitFormComponent],
    }).compileComponents();
  });

  function create() {
    return TestBed.createComponent(UnitFormComponent);
  }

  function inputsOfType(fixture: ReturnType<typeof create>, type: string): HTMLInputElement[] {
    return Array.from(
      fixture.nativeElement.querySelectorAll(
        `input[type="${type}"]`,
      ) as NodeListOf<HTMLInputElement>,
    );
  }

  function typeSelect(fixture: ReturnType<typeof create>): HTMLSelectElement {
    return fixture.nativeElement.querySelector('select') as HTMLSelectElement;
  }

  it('emite los valores por defecto y oculta el factor de conversión', () => {
    const fixture = create();
    const emissions: ReturnType<UnitFormComponent['getFormValues']>[] = [];
    fixture.componentInstance.formChange.subscribe((values) => emissions.push(values));
    fixture.detectChanges();

    expect(emissions.at(-1)).toEqual({
      name: '',
      abbreviation: '',
      type: null,
      isBaseUnit: true,
      baseUnitId: null,
      conversionFactor: '',
    });
    expect(inputsOfType(fixture, 'number').length).toBe(0);
  });

  it('al desmarcar unidad base muestra unidad base y factor de conversión', () => {
    const fixture = create();
    const emissions: boolean[] = [];
    fixture.componentInstance.isBaseUnitChange.subscribe((value) => emissions.push(value));
    fixture.detectChanges();

    const checkbox = inputsOfType(fixture, 'checkbox')[0];
    checkbox.checked = false;
    checkbox.dispatchEvent(new Event('change'));
    fixture.detectChanges();

    expect(emissions.at(-1)).toBe(false);
    expect(fixture.nativeElement.querySelectorAll('select').length).toBe(2);
    expect(inputsOfType(fixture, 'number').length).toBe(1);
  });

  it('emite typeChange al seleccionar un tipo', () => {
    const fixture = create();
    const emissions: (UnitType | null)[] = [];
    fixture.componentInstance.typeChange.subscribe((value) => emissions.push(value));
    fixture.detectChanges();

    const select = typeSelect(fixture);
    select.value = UnitType.MASS;
    select.dispatchEvent(new Event('change'));
    fixture.detectChanges();

    expect(emissions.at(-1)).toBe(UnitType.MASS);
  });

  it('muestra los errores de los campos obligatorios al disparar submitTrigger', () => {
    const fixture = create();
    fixture.componentRef.setInput('submitTrigger', 1);
    fixture.detectChanges();
    fixture.detectChanges();

    const text = fixture.nativeElement.textContent as string;
    expect(text).toContain('El nombre es requerido');
    expect(text).toContain('La abreviación es requerida');
    expect(text).toContain('El tipo es requerido');
  });

  it('muestra los errores de backend por campo', () => {
    const fixture = create();
    fixture.componentRef.setInput('fieldErrors', {
      name: 'Ya existe una unidad con ese nombre',
      abbreviation: 'La abreviación ya está en uso',
      conversionFactor: 'El factor no es válido',
    });
    fixture.detectChanges();
    const checkbox = inputsOfType(fixture, 'checkbox')[0];
    checkbox.checked = false;
    checkbox.dispatchEvent(new Event('change'));
    fixture.detectChanges();

    const text = fixture.nativeElement.textContent as string;
    expect(text).toContain('Ya existe una unidad con ese nombre');
    expect(text).toContain('La abreviación ya está en uso');
    expect(text).toContain('El factor no es válido');
  });

  it('en modo edición oculta tipo y unidad base y carga los valores', () => {
    const fixture = create();
    fixture.componentRef.setInput('isEditMode', true);
    fixture.componentRef.setInput('formName', 'Kilogramo');
    fixture.componentRef.setInput('formAbbreviation', 'kg');
    fixture.detectChanges();

    expect(fixture.nativeElement.querySelectorAll('select').length).toBe(0);
    expect(inputsOfType(fixture, 'checkbox').length).toBe(0);
    const values = fixture.componentInstance.getFormValues();
    expect(values.name).toBe('Kilogramo');
    expect(values.abbreviation).toBe('kg');
  });

  it('valida que el factor de conversión sea mayor a 0', () => {
    const fixture = create();
    fixture.detectChanges();

    const checkbox = inputsOfType(fixture, 'checkbox')[0];
    checkbox.checked = false;
    checkbox.dispatchEvent(new Event('change'));
    fixture.detectChanges();

    const factor = inputsOfType(fixture, 'number')[0];
    factor.value = '-3';
    factor.dispatchEvent(new Event('input'));
    factor.dispatchEvent(new Event('blur'));
    fixture.detectChanges();

    expect(fixture.nativeElement.textContent).toContain('El factor debe ser mayor a 0');
  });
});

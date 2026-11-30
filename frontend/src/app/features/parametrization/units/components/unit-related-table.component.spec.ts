import { TestBed } from '@angular/core/testing';
import { By } from '@angular/platform-browser';
import { unitRelated } from '../../../../../testing/fixtures';
import { UnitRelatedTableComponent } from './unit-related-table.component';

describe('UnitRelatedTableComponent', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [UnitRelatedTableComponent],
    }).compileComponents();
  });

  function setup(): HTMLElement {
    const fixture = TestBed.createComponent(UnitRelatedTableComponent);
    fixture.componentRef.setInput('baseName', 'Unidad');
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  }

  it('muestra la cabecera y las filas de unidades derivadas', () => {
    const fixture = TestBed.createComponent(UnitRelatedTableComponent);
    fixture.componentRef.setInput('baseName', 'Unidad');
    fixture.componentRef.setInput('relatedUnits', [
      unitRelated(),
      unitRelated({ id: 'unit-3', name: 'Docena', abbreviation: 'doc', conversionFactor: 12 }),
    ]);
    fixture.detectChanges();

    const host = fixture.nativeElement as HTMLElement;
    expect(host.textContent).toContain('Unidad Base');
    expect(host.textContent).toContain('Unidad Derivada');
    expect(host.textContent).toContain('Docena');
    expect(host.textContent).toContain('doc');
    expect(host.textContent).toContain('12');
  });

  it('repite el nombre base en cada fila de la tabla', () => {
    const fixture = TestBed.createComponent(UnitRelatedTableComponent);
    fixture.componentRef.setInput('baseName', 'Kilogramo');
    fixture.componentRef.setInput('relatedUnits', [
      unitRelated(),
      unitRelated({ id: 'unit-3', name: 'Docena', abbreviation: 'doc', conversionFactor: 12 }),
    ]);
    fixture.detectChanges();

    const host = fixture.nativeElement as HTMLElement;
    const menciones = host.textContent?.split('Kilogramo').length ?? 0;
    expect(menciones - 1).toBe(2);
  });

  it('muestra el estado vacío cuando no hay unidades derivadas', () => {
    const host = setup();

    expect(host.textContent).toContain('No hay unidades derivadas registradas');
    expect(fixtureRows(host).length).toBe(0);
  });

  it('muestra el spinner de carga mientras se consultan las unidades', () => {
    const fixture = TestBed.createComponent(UnitRelatedTableComponent);
    fixture.componentRef.setInput('isLoading', true);
    fixture.detectChanges();

    const host = fixture.nativeElement as HTMLElement;
    expect(host.textContent).toContain('Cargando unidades derivadas...');
    expect(host.querySelector('.animate-spin')).toBeTruthy();
    expect(fixture.debugElement.query(By.css('table'))).toBeNull();
  });

  function fixtureRows(host: HTMLElement): Element[] {
    return Array.from(host.querySelectorAll('.grid > div'));
  }
});

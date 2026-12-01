import { Component, ViewChild, ViewContainerRef, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import type { ComponentFixture } from '@angular/core/testing';
import { unitDetail, unitRelated } from '../../../../../testing/fixtures';
import { UnitType } from '../../../../core/constants/unit-type.constants';
import type { MeasurementUnitDetail } from '../../../../core/models/responses/unit.responses';
import { UnitEditModalComponent } from './unit-edit-modal.component';

@Component({
  standalone: true,
  imports: [UnitEditModalComponent],
  template: `
    <bt-unit-edit-modal
      [formName]="formName()"
      [formAbbreviation]="formAbbreviation()"
      [formType]="formType()"
      [formIsBaseUnit]="formIsBaseUnit()"
      [isLoadingDetail]="isLoadingDetail()"
      [selectedDetail]="selectedDetail()"
      [relatedUnits]="relatedUnits()"
      #modal
    />
    <ng-container #anchor />
  `,
})
class HostComponent {
  readonly formName = signal('Caja');
  readonly formAbbreviation = signal('cja');
  readonly formType = signal<UnitType | null>(UnitType.QUANTITY);
  readonly formIsBaseUnit = signal(true);
  readonly isLoadingDetail = signal(false);
  readonly selectedDetail = signal<MeasurementUnitDetail | null>(null);
  readonly relatedUnits = signal([unitRelated()]);

  @ViewChild('modal', { static: true }) modal!: UnitEditModalComponent;
  @ViewChild('anchor', { static: true, read: ViewContainerRef }) anchor!: ViewContainerRef;

  attachTemplate(): void {
    this.anchor.createEmbeddedView(this.modal.templateRef);
  }
}

describe('UnitEditModalComponent', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({ imports: [HostComponent] }).compileComponents();
  });

  /** Instancia la vista del `<ng-template>` con los inputs ya preparados. */
  async function setup(prepare?: (host: HostComponent) => void): Promise<{
    fixture: ComponentFixture<HostComponent>;
    modal: UnitEditModalComponent;
    host: HTMLElement;
  }> {
    const fixture = TestBed.createComponent(HostComponent);
    fixture.detectChanges();

    const hostComponent = fixture.componentInstance;
    prepare?.(hostComponent);

    hostComponent.attachTemplate();
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();

    return {
      fixture,
      modal: hostComponent.modal,
      host: fixture.nativeElement as HTMLElement,
    };
  }

  it('muestra el spinner mientras carga el detalle y oculta el formulario', async () => {
    const { host } = await setup((instance) => instance.isLoadingDetail.set(true));

    expect(host.textContent).toContain('Cargando datos...');
    expect(host.querySelector('bt-unit-form')).toBeNull();
  });

  it('precarga nombre, abreviación y tipo de la unidad en solo lectura', async () => {
    const { host } = await setup((instance) => instance.selectedDetail.set(unitDetail()));

    const nombre = host.querySelector<HTMLInputElement>('input[placeholder="Ej: Kilogramo"]');
    const abreviatura = host.querySelector<HTMLInputElement>('input[placeholder="Ej: kg"]');
    const tipo = host.querySelector<HTMLInputElement>('input[readonly]');

    expect(nombre?.value).toBe('Caja');
    expect(abreviatura?.value).toBe('cja');
    expect(tipo?.value).toBe('Cantidad');
    expect(tipo?.readOnly).toBe(true);
  });

  it('marca el checkbox de unidad base como deshabilitado', async () => {
    const { host } = await setup();

    const checkbox = host.querySelector<HTMLInputElement>('input[type="checkbox"]');
    expect(checkbox?.disabled).toBe(true);
    expect(checkbox?.checked).toBe(true);
    expect(host.textContent).toContain('Sí');
  });

  it('muestra la tabla de unidades derivadas cuando es unidad base', async () => {
    const { host } = await setup((instance) => instance.selectedDetail.set(unitDetail()));

    expect(host.querySelector('bt-unit-related-table')).not.toBeNull();
    expect(host.textContent).toContain('Unidades derivadas');
  });

  it('triggerSubmit arma la petición de actualización con los valores del formulario', async () => {
    const { modal } = await setup((instance) => {
      instance.formName.set('Docena');
      instance.formAbbreviation.set('doc');
    });

    expect(modal.triggerSubmit()).toEqual({
      name: 'Docena',
      abbreviation: 'doc',
      conversionFactor: undefined,
      isActive: true,
    });
  });

  it('reset limpia los valores actuales y el contador de envíos', async () => {
    const { modal } = await setup();

    modal.triggerSubmit();
    modal.reset();

    expect(modal.submitCount()).toBe(0);
    expect(modal.currentValues()).toEqual({
      name: '',
      abbreviation: '',
      type: null,
      isBaseUnit: true,
      baseUnitId: null,
      conversionFactor: '',
    });
  });
});

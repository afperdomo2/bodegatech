import { Component, ViewChild, ViewContainerRef } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import type { ComponentFixture } from '@angular/core/testing';
import { warehouse } from '../../../../../testing/fixtures';
import { WarehouseEditModalComponent } from './warehouse-edit-modal.component';

@Component({
  standalone: true,
  imports: [WarehouseEditModalComponent],
  template: `
    <bt-warehouse-edit-modal #modal />
    <ng-container #anchor />
  `,
})
class HostComponent {
  @ViewChild('modal', { static: true }) modal!: WarehouseEditModalComponent;
  @ViewChild('anchor', { static: true, read: ViewContainerRef }) anchor!: ViewContainerRef;

  attachTemplate(): void {
    this.anchor.createEmbeddedView(this.modal.templateRef);
  }
}

describe('WarehouseEditModalComponent', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({ imports: [HostComponent] }).compileComponents();
  });

  /** Instancia la vista del `<ng-template>` después de preparar el detalle. */
  async function setup(prepare?: (modal: WarehouseEditModalComponent) => void): Promise<{
    fixture: ComponentFixture<HostComponent>;
    modal: WarehouseEditModalComponent;
    host: HTMLElement;
  }> {
    const fixture = TestBed.createComponent(HostComponent);
    fixture.detectChanges();

    const modal = fixture.componentInstance.modal;
    prepare?.(modal);

    fixture.componentInstance.attachTemplate();
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();

    return { fixture, modal, host: fixture.nativeElement as HTMLElement };
  }

  it('carga los datos de la bodega en el formulario del modal', async () => {
    const { host } = await setup((modal) => modal.loadWarehouseData(warehouse()));

    const nombre = host.querySelector<HTMLInputElement>('input[maxlength="255"]');
    const codigo = host.querySelector<HTMLInputElement>('input[maxlength="50"]');
    const descripcion = host.querySelector<HTMLTextAreaElement>('textarea[rows="3"]');

    expect(nombre?.value).toBe('Bodega principal');
    expect(codigo?.value).toBe('BOD-01');
    expect(descripcion?.value).toBe('Almacenamiento principal');
  });

  it('triggerSubmit arma la petición con ubicación y estado activo', async () => {
    const { modal } = await setup((instance) =>
      instance.loadWarehouseData(warehouse({ isActive: false })),
    );

    expect(modal.triggerSubmit()).toEqual({
      name: 'Bodega principal',
      code: 'BOD-01',
      description: 'Almacenamiento principal',
      location: 'Sede norte',
      isActive: false,
    });
  });

  it('triggerSubmit omite la ubicación cuando está vacía', async () => {
    const { modal } = await setup((instance) =>
      instance.loadWarehouseData(warehouse({ location: null })),
    );

    const result = modal.triggerSubmit();
    expect(result).not.toBe(false);
    expect(result && 'location' in result).toBe(false);
  });

  it('triggerSubmit devuelve false cuando faltan campos obligatorios', async () => {
    const { fixture, modal } = await setup();

    modal.reset();
    fixture.detectChanges();

    expect(modal.triggerSubmit()).toBe(false);
    expect(modal.submitCount()).toBe(1);
  });

  it('reset limpia los valores actuales y el contador de envíos', async () => {
    const { modal } = await setup((instance) => instance.loadWarehouseData(warehouse()));

    modal.triggerSubmit();
    modal.reset();

    expect(modal.submitCount()).toBe(0);
    expect(modal.currentValues()).toEqual({
      name: '',
      code: '',
      location: '',
      description: '',
    });
  });
});

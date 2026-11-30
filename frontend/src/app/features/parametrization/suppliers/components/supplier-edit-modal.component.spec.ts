import { Component, ViewChild, ViewContainerRef } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import type { ComponentFixture } from '@angular/core/testing';
import { supplier } from '../../../../../testing/fixtures';
import { SupplierEditModalComponent } from './supplier-edit-modal.component';

@Component({
  standalone: true,
  imports: [SupplierEditModalComponent],
  template: `
    <bt-supplier-edit-modal #modal />
    <ng-container #anchor />
  `,
})
class HostComponent {
  @ViewChild('modal', { static: true }) modal!: SupplierEditModalComponent;
  @ViewChild('anchor', { static: true, read: ViewContainerRef }) anchor!: ViewContainerRef;

  attachTemplate(): void {
    this.anchor.createEmbeddedView(this.modal.templateRef);
  }
}

describe('SupplierEditModalComponent', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({ imports: [HostComponent] }).compileComponents();
  });

  /** Instancia la vista del `<ng-template>` después de preparar el detalle. */
  async function setup(prepare?: (modal: SupplierEditModalComponent) => void): Promise<{
    fixture: ComponentFixture<HostComponent>;
    modal: SupplierEditModalComponent;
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

  it('carga los datos del proveedor en el formulario del modal', async () => {
    const { host } = await setup((modal) => modal.loadSupplierData(supplier()));

    const nombre = host.querySelector<HTMLInputElement>('input[maxlength="255"]');
    const nit = host.querySelector<HTMLInputElement>('input[maxlength="50"]');
    const email = host.querySelector<HTMLInputElement>('input[type="email"]');

    expect(nombre?.value).toBe('Distribuidora Andina');
    expect(nit?.value).toBe('900123456-7');
    expect(email?.value).toBe('compras@andina.com');
  });

  it('muestra el toggle de proveedor activo con el estado del detalle', async () => {
    const { host } = await setup((modal) =>
      modal.loadSupplierData(supplier({ isActive: false })),
    );

    const toggle = host.querySelector<HTMLInputElement>('bt-toggle-switch input[type="checkbox"]');
    expect(host.textContent).toContain('Proveedor activo');
    expect(toggle?.checked).toBe(false);
  });

  it('triggerSubmit arma la petición con los valores editados y el estado activo', async () => {
    const { modal } = await setup((instance) =>
      instance.loadSupplierData(supplier({ isActive: false })),
    );

    expect(modal.triggerSubmit()).toEqual({
      name: 'Distribuidora Andina',
      nit: '900123456-7',
      contactName: 'Ana Pérez',
      email: 'compras@andina.com',
      phone: '3001234567',
      address: 'Calle 100 #20-30',
      isActive: false,
    });
  });

  it('triggerSubmit devuelve false cuando el formulario está vacío', async () => {
    const { fixture, modal } = await setup();

    modal.reset();
    fixture.detectChanges();

    expect(modal.triggerSubmit()).toBe(false);
    expect(modal.submitCount()).toBe(1);
  });

  it('reset limpia los valores actuales y el contador de envíos', async () => {
    const { modal } = await setup((instance) => instance.loadSupplierData(supplier()));

    modal.triggerSubmit();
    modal.reset();

    expect(modal.submitCount()).toBe(0);
    expect(modal.currentValues().name).toBe('');
    expect(modal.currentValues().email).toBe('');
  });
});

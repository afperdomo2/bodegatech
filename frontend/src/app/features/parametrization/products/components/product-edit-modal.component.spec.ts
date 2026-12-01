import { Component, ViewChild, ViewContainerRef, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { By } from '@angular/platform-browser';
import type { ComponentFixture } from '@angular/core/testing';
import { category, productDetail, supplier, unit } from '../../../../../testing/fixtures';
import type { ProductDetail } from '../../../../core/models/responses/product.responses';
import { ProductEditModalComponent } from './product-edit-modal.component';

@Component({
  standalone: true,
  imports: [ProductEditModalComponent],
  template: `
    <bt-product-edit-modal
      [isLoadingDetail]="isLoadingDetail()"
      [generalError]="generalError()"
      [detailedProduct]="detailedProduct()"
      [categories]="categories()"
      [units]="units()"
      [suppliers]="suppliers()"
      #modal
    />
    <ng-container #anchor />
  `,
})
class HostComponent {
  readonly isLoadingDetail = signal(false);
  readonly generalError = signal<string | null>(null);
  readonly detailedProduct = signal<ProductDetail | null>(null);
  readonly categories = signal([category()]);
  readonly units = signal([unit()]);
  readonly suppliers = signal([supplier()]);

  @ViewChild('modal', { static: true }) modal!: ProductEditModalComponent;
  @ViewChild('anchor', { static: true, read: ViewContainerRef }) anchor!: ViewContainerRef;

  attachTemplate(): void {
    this.anchor.createEmbeddedView(this.modal.editModalTemplate);
  }
}

describe('ProductEditModalComponent', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({ imports: [HostComponent] }).compileComponents();
  });

  /**
   * El componente solo declara un `<ng-template>`; el host instancia esa vista
   * embebida para verificar el contenido que el padre proyecta. `prepare` corre
   * antes de crear el formulario hijo, igual que hace el padre al abrir el modal.
   */
  async function setup(prepare?: (modal: ProductEditModalComponent) => void): Promise<{
    fixture: ComponentFixture<HostComponent>;
    modal: ProductEditModalComponent;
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

  it('muestra el spinner y oculta el formulario mientras carga el detalle', async () => {
    const { fixture, host } = await setup();

    fixture.componentInstance.isLoadingDetail.set(true);
    fixture.detectChanges();

    expect(host.querySelector('.animate-spin')).toBeTruthy();
    expect(host.querySelector('bt-product-form')).toBeNull();
  });

  it('precarga los campos del producto al cargar el detalle', async () => {
    const { host } = await setup((modal) => modal.loadProductData(productDetail()));

    const nombre = host.querySelector<HTMLInputElement>('input[maxlength="100"]');
    const precioVenta = host.querySelector<HTMLInputElement>('input[type="number"]');
    const categoria = host.querySelector<HTMLSelectElement>('select');

    expect(nombre?.value).toBe('Laptop Lenovo ThinkPad');
    expect(precioVenta?.value).toBe('1250000.5');
    expect(categoria?.value).toBe('cat-1');
  });

  it('mantiene el SKU en solo lectura con el valor del detalle', async () => {
    const { host } = await setup((modal) => modal.loadProductData(productDetail()));

    const sku = host.querySelector<HTMLInputElement>('input[placeholder="Ej: ARZ-INT-001"]');
    expect(sku?.readOnly).toBe(true);
    expect(sku?.value).toBe('LAP-ELE-0001');
  });

  it('muestra el error general recibido por input', async () => {
    const { fixture, host } = await setup();

    fixture.componentInstance.generalError.set('No se pudo actualizar el producto');
    fixture.detectChanges();

    expect(host.textContent).toContain('No se pudo actualizar el producto');
  });

  it('triggerSubmit devuelve la petición de actualización con los datos cargados', async () => {
    const { modal } = await setup((instance) => instance.loadProductData(productDetail()));

    expect(modal.triggerSubmit()).toEqual({
      name: 'Laptop Lenovo ThinkPad',
      description: 'Laptop de trabajo',
      salePrice: 1250000.5,
      costPrice: 900000,
      categoryId: 'cat-1',
      unitId: 'unit-1',
      supplierId: 'sup-1',
      minStock: 2,
      maxStock: 20,
      barcode: '7701234567890',
      isActive: true,
    });
  });

  it('triggerSubmit devuelve false si los datos obligatorios están vacíos', async () => {
    const { fixture, modal } = await setup();

    modal.reset();
    fixture.detectChanges();

    expect(modal.triggerSubmit()).toBe(false);
    expect(modal.submitCount()).toBe(1);
  });

  it('reset limpia los valores del formulario y el contador de envíos', async () => {
    const { modal } = await setup((instance) => instance.loadProductData(productDetail()));

    modal.triggerSubmit();
    modal.reset();

    expect(modal.submitCount()).toBe(0);
    expect(modal.formValues().name).toBe('');
    expect(modal.formValues().sku).toBe('');
  });

  it('renderiza el formulario de producto en modo edición', async () => {
    const { fixture } = await setup();

    expect(fixture.debugElement.query(By.css('bt-product-form'))).not.toBeNull();
  });
});

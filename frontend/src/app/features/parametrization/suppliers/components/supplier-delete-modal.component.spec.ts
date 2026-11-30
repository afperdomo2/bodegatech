import { TestBed } from '@angular/core/testing';
import { SupplierDeleteModalComponent } from './supplier-delete-modal.component';

describe('SupplierDeleteModalComponent', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [SupplierDeleteModalComponent],
    }).compileComponents();
  });

  function setup(name = 'Distribuidora Andina') {
    const fixture = TestBed.createComponent(SupplierDeleteModalComponent);
    fixture.componentRef.setInput('supplierName', name);
    fixture.detectChanges();
    const viewRef = fixture.componentInstance.templateRef.createEmbeddedView({});
    viewRef.detectChanges();
    const root = document.createElement('div');
    for (const node of viewRef.rootNodes) {
      root.appendChild(node as Node);
    }
    return { fixture, viewRef, root };
  }

  it('muestra el nombre del proveedor y la advertencia', () => {
    const { root } = setup();

    expect(root.textContent).toContain('Distribuidora Andina');
    expect(root.textContent).toContain('Esta acción no se puede deshacer');
  });

  it('muestra el error general cuando el backend rechaza la eliminación', () => {
    const { fixture, viewRef, root } = setup();
    fixture.componentRef.setInput('generalError', 'El proveedor tiene productos asociados');
    fixture.detectChanges();
    viewRef.detectChanges();

    expect(root.textContent).toContain('El proveedor tiene productos asociados');
  });

  it('no muestra el bloque de error cuando generalError es nulo', () => {
    const { root } = setup();

    expect(root.querySelector('[class*="bg-error"]')).toBeNull();
  });
});

import { TestBed } from '@angular/core/testing';
import { WarehouseDeleteModalComponent } from './warehouse-delete-modal.component';

describe('WarehouseDeleteModalComponent', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [WarehouseDeleteModalComponent],
    }).compileComponents();
  });

  function setup(name = 'Bodega principal') {
    const fixture = TestBed.createComponent(WarehouseDeleteModalComponent);
    fixture.componentRef.setInput('warehouseName', name);
    fixture.detectChanges();
    const viewRef = fixture.componentInstance.templateRef.createEmbeddedView({});
    viewRef.detectChanges();
    const root = document.createElement('div');
    for (const node of viewRef.rootNodes) {
      root.appendChild(node as Node);
    }
    return { fixture, viewRef, root };
  }

  it('muestra el nombre de la bodega y la advertencia', () => {
    const { root } = setup();

    expect(root.textContent).toContain('Bodega principal');
    expect(root.textContent).toContain('Esta acción no se puede deshacer');
  });

  it('muestra el error general cuando el backend rechaza la eliminación', () => {
    const { fixture, viewRef, root } = setup();
    fixture.componentRef.setInput('generalError', 'La bodega tiene inventario asociado');
    fixture.detectChanges();
    viewRef.detectChanges();

    expect(root.textContent).toContain('La bodega tiene inventario asociado');
  });

  it('no muestra el bloque de error cuando generalError es nulo', () => {
    const { root } = setup();

    expect(root.querySelector('[class*="bg-error"]')).toBeNull();
  });
});

import { TestBed } from '@angular/core/testing';
import { ProductDeleteModalComponent } from './product-delete-modal.component';

describe('ProductDeleteModalComponent', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [ProductDeleteModalComponent],
    }).compileComponents();
  });

  function setup(name = 'Arroz Integral') {
    const fixture = TestBed.createComponent(ProductDeleteModalComponent);
    fixture.componentRef.setInput('productName', name);
    fixture.detectChanges();
    const viewRef = fixture.componentInstance.deleteModalTemplate.createEmbeddedView({});
    viewRef.detectChanges();
    const root = viewRef.rootNodes[0] as HTMLElement;
    return { fixture, viewRef, root };
  }

  it('muestra el nombre del producto y la advertencia', () => {
    const { root } = setup();
    expect(root.textContent).toContain('Arroz Integral');
    expect(root.textContent).toContain('Esta acción no se puede deshacer');
  });

  it('muestra el error general cuando el backend rechaza la eliminación', () => {
    const { fixture, viewRef, root } = setup();
    fixture.componentRef.setInput('generalError', 'No se puede eliminar si tiene movimientos');
    fixture.detectChanges();
    viewRef.detectChanges();
    expect(root.textContent).toContain('No se puede eliminar si tiene movimientos');
  });

  it('no muestra el bloque de error cuando generalError es nulo', () => {
    const { root } = setup();
    expect(root.querySelector('[class*="bg-error"]')).toBeNull();
  });
});

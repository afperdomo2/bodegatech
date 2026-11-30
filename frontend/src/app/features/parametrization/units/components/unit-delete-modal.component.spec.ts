import { TestBed } from '@angular/core/testing';
import { UnitDeleteModalComponent } from './unit-delete-modal.component';

describe('UnitDeleteModalComponent', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [UnitDeleteModalComponent],
    }).compileComponents();
  });

  function setup(name = 'Kilogramo') {
    const fixture = TestBed.createComponent(UnitDeleteModalComponent);
    fixture.componentRef.setInput('unitName', name);
    fixture.detectChanges();
    const viewRef = fixture.componentInstance.templateRef.createEmbeddedView({});
    viewRef.detectChanges();
    const root = viewRef.rootNodes[0] as HTMLElement;
    return { fixture, viewRef, root };
  }

  it('muestra el nombre de la unidad y la advertencia', () => {
    const { root } = setup();

    expect(root.textContent).toContain('Kilogramo');
    expect(root.textContent).toContain('Esta acción no se puede deshacer');
  });

  it('muestra el error general cuando el backend rechaza la eliminación', () => {
    const { fixture, viewRef, root } = setup();
    fixture.componentRef.setInput('generalError', 'La unidad está en uso por productos');
    fixture.detectChanges();
    viewRef.detectChanges();

    expect(root.textContent).toContain('La unidad está en uso por productos');
  });

  it('no muestra el bloque de error cuando generalError es nulo', () => {
    const { root } = setup();

    expect(root.querySelector('[class*="bg-error"]')).toBeNull();
  });
});

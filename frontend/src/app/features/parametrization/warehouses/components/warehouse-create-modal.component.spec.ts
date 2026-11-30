import { TestBed } from '@angular/core/testing';
import { WarehouseCreateModalComponent } from './warehouse-create-modal.component';

describe('WarehouseCreateModalComponent', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [WarehouseCreateModalComponent],
    }).compileComponents();
  });

  function setup() {
    const fixture = TestBed.createComponent(WarehouseCreateModalComponent);
    fixture.detectChanges();
    const viewRef = fixture.componentInstance.templateRef.createEmbeddedView({});
    viewRef.detectChanges();
    const root = viewRef.rootNodes[0] as HTMLElement;
    return { fixture, viewRef, root };
  }

  function textInputs(root: HTMLElement): HTMLInputElement[] {
    return Array.from(
      root.querySelectorAll('input[type="text"]') as NodeListOf<HTMLInputElement>,
    );
  }

  function textareas(root: HTMLElement): HTMLTextAreaElement[] {
    return Array.from(root.querySelectorAll('textarea') as NodeListOf<HTMLTextAreaElement>);
  }

  function typeInto(el: HTMLInputElement | HTMLTextAreaElement, value: string): void {
    el.value = value;
    el.dispatchEvent(new Event('input'));
  }

  it('triggerSubmit devuelve false y muestra los errores cuando está vacío', () => {
    const { fixture, viewRef, root } = setup();

    expect(fixture.componentInstance.triggerSubmit()).toBe(false);
    expect(fixture.componentInstance.submitCount()).toBe(1);

    viewRef.detectChanges();
    expect(root.textContent).toContain('El nombre es requerido');
    expect(root.textContent).toContain('El código es requerido');
    expect(root.textContent).toContain('La descripción es requerida');
  });

  it('triggerSubmit devuelve la petición con ubicación cuando es válido', () => {
    const { fixture, viewRef, root } = setup();

    const text = textInputs(root);
    typeInto(text[0], 'Bodega Sur');
    typeInto(text[1], 'BOD-02');
    const fields = textareas(root);
    typeInto(fields[0], 'Sede sur');
    typeInto(fields[1], 'Almacenamiento secundario');
    viewRef.detectChanges();

    const request = fixture.componentInstance.triggerSubmit();
    expect(request).not.toBe(false);
    if (request !== false) {
      expect(request.name).toBe('Bodega Sur');
      expect(request.code).toBe('BOD-02');
      expect(request.description).toBe('Almacenamiento secundario');
      expect(request.location).toBe('Sede sur');
    }
  });

  it('omite la ubicación cuando queda vacía', () => {
    const { fixture, viewRef, root } = setup();

    const text = textInputs(root);
    typeInto(text[0], 'Bodega Sur');
    typeInto(text[1], 'BOD-02');
    typeInto(textareas(root)[1], 'Almacenamiento secundario');
    viewRef.detectChanges();

    const request = fixture.componentInstance.triggerSubmit();
    expect(request).not.toBe(false);
    if (request !== false) {
      expect(request).not.toHaveProperty('location');
    }
  });
});

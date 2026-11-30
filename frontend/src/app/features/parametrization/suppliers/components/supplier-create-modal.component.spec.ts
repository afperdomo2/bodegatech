import { TestBed } from '@angular/core/testing';
import { SupplierCreateModalComponent } from './supplier-create-modal.component';

describe('SupplierCreateModalComponent', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [SupplierCreateModalComponent],
    }).compileComponents();
  });

  function setup() {
    const fixture = TestBed.createComponent(SupplierCreateModalComponent);
    fixture.detectChanges();
    const viewRef = fixture.componentInstance.templateRef.createEmbeddedView({});
    viewRef.detectChanges();
    const root = viewRef.rootNodes[0] as HTMLElement;
    return { fixture, viewRef, root };
  }

  function inputsOfType(root: HTMLElement, type: string): HTMLInputElement[] {
    return Array.from(
      root.querySelectorAll(`input[type="${type}"]`) as NodeListOf<HTMLInputElement>,
    );
  }

  function typeInto(el: HTMLInputElement | HTMLTextAreaElement, value: string): void {
    el.value = value;
    el.dispatchEvent(new Event('input'));
  }

  function fillValidForm(root: HTMLElement): void {
    const textInputs = inputsOfType(root, 'text');
    typeInto(textInputs[0], 'Distribuidora Andina');
    typeInto(textInputs[1], '900123456-7');
    typeInto(textInputs[2], 'Ana Pérez');
    typeInto(inputsOfType(root, 'email')[0], 'compras@andina.com');
    typeInto(textInputs[3], '3001234567');
    const address = root.querySelector('textarea') as HTMLTextAreaElement;
    typeInto(address, 'Calle 100 #20-30');
  }

  it('triggerSubmit devuelve false y marca los errores cuando está vacío', () => {
    const { fixture, viewRef, root } = setup();

    expect(fixture.componentInstance.triggerSubmit()).toBe(false);
    expect(fixture.componentInstance.submitCount()).toBe(1);

    viewRef.detectChanges();
    expect(root.textContent).toContain('El nombre es requerido');
  });

  it('triggerSubmit devuelve la petición completa cuando es válido', () => {
    const { fixture, viewRef, root } = setup();

    fillValidForm(root);
    viewRef.detectChanges();

    const request = fixture.componentInstance.triggerSubmit();
    expect(request).not.toBe(false);
    if (request !== false) {
      expect(request.name).toBe('Distribuidora Andina');
      expect(request.nit).toBe('900123456-7');
      expect(request.email).toBe('compras@andina.com');
      expect(request.address).toBe('Calle 100 #20-30');
    }
  });

  it('rechaza un email con formato inválido', () => {
    const { fixture, root } = setup();

    fillValidForm(root);
    typeInto(inputsOfType(root, 'email')[0], 'correo-invalido');

    expect(fixture.componentInstance.hasErrors()).toBe(true);
    expect(fixture.componentInstance.triggerSubmit()).toBe(false);
  });
});

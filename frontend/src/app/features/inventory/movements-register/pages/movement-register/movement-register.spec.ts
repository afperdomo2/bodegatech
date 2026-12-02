import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { MovementType } from '../../../../../core/constants/movement-type.constants';
import { ToastService } from '../../../../../shared/services/toast.service';
import { AuthService } from '../../../../../core/auth/auth.service';
import { MovementRegisterStateService } from '../../state/movement-register-state.service';
import type { RichSelectOption } from '../../state/movement-register-state.service';
import { MovementRegisterComponent } from './movement-register';

describe('MovementRegisterComponent', () => {
  let state: ReturnType<typeof createStateMock>;
  let toastService: ToastService;
  const canAdjust = signal(false);

  function createStateMock() {
    const warehouses = signal<RichSelectOption[]>([
      { value: 'wh-1', label: 'Bodega principal', sublabels: ['BOD-01', 'Sede norte'] },
    ]);
    const products = signal<RichSelectOption[]>([
      {
        value: 'prod-1',
        label: 'Laptop Lenovo ThinkPad',
        sublabels: ['LAP-ELE-0001', 'Electrónica'],
      },
    ]);
    const suppliers = signal<RichSelectOption[]>([
      { value: 'sup-1', label: 'Distribuidora Andina', sublabels: ['900123456-7'] },
    ]);
    const isLoadingOptions = signal(false);
    const isSubmitting = signal(false);
    const fieldErrors = signal<Record<string, string>>({});
    const generalError = signal<string | null>(null);
    const operationSuccess = signal(0);

    return {
      warehouses,
      products,
      suppliers,
      isLoadingOptions,
      isSubmitting,
      fieldErrors,
      generalError,
      operationSuccess,
      loadFormOptions: vi.fn(),
      createMovement: vi.fn(),
      clearErrors: vi.fn(),
      clearOperationSuccess: vi.fn(() => operationSuccess.set(0)),
    };
  }

  beforeEach(async () => {
    state = createStateMock();
    canAdjust.set(false);

    await TestBed.configureTestingModule({
      imports: [MovementRegisterComponent],
      providers: [
        { provide: MovementRegisterStateService, useValue: state },
        {
          provide: AuthService,
          useValue: {
            can: (permission: string) => permission === 'movements:adjust' && canAdjust(),
          },
        },
      ],
    }).compileComponents();

    toastService = TestBed.inject(ToastService);
  });

  function setup(): {
    fixture: ReturnType<typeof TestBed.createComponent<MovementRegisterComponent>>;
    component: MovementRegisterComponent;
    element: HTMLElement;
  } {
    const fixture = TestBed.createComponent(MovementRegisterComponent);
    fixture.detectChanges();
    return {
      fixture,
      component: fixture.componentInstance,
      element: fixture.nativeElement as HTMLElement,
    };
  }

  function findButton(element: HTMLElement, text: string): HTMLButtonElement | undefined {
    return Array.from(element.querySelectorAll('button')).find((button) =>
      button.textContent?.includes(text),
    );
  }

  it('oculta los ajustes a un rol sin permiso', () => {
    const { component } = setup();

    const values = component.movementTypeOptions().map((option) => option.value);

    expect(values).not.toContain(MovementType.ADJUSTMENT_POS);
    expect(values).not.toContain(MovementType.ADJUSTMENT_NEG);
  });

  it('muestra los ajustes a un rol con permiso', () => {
    canAdjust.set(true);
    const { component } = setup();

    const values = component.movementTypeOptions().map((option) => option.value);

    expect(values).toContain(MovementType.ADJUSTMENT_POS);
    expect(values).toContain(MovementType.ADJUSTMENT_NEG);
  });

  it('carga las opciones del formulario al iniciar', () => {
    const { element } = setup();

    expect(state.loadFormOptions).toHaveBeenCalled();
    expect(element.textContent).toContain('Registrar Movimiento');
    expect(findButton(element, 'Limpiar')?.disabled).toBe(true);
  });

  it('bloquea el envío cuando el carrito y los campos obligatorios están vacíos', () => {
    const { component, element } = setup();

    component.submitForm();
    TestBed.tick();

    expect(state.createMovement).not.toHaveBeenCalled();
    expect(component.hasErrors()).toBe(true);
    expect(component.itemsError()).toBe('Debe agregar al menos un producto');
    expect(element.textContent).toContain('El tipo de movimiento es requerido');
    expect(element.textContent).toContain('La bodega es requerida');
  });

  it('agrega una fila de producto al carrito', () => {
    const { element } = setup();

    findButton(element, 'Agregar Producto')?.click();
    TestBed.tick();

    expect(element.textContent).toContain('2 item(s)');
    expect(element.textContent).toContain('Total de ítems');
  });

  it('envía el movimiento cuando el formulario es válido', () => {
    const { component } = setup();

    component.formType.set(MovementType.PURCHASE_ENTRY);
    component.formWarehouseId.set('wh-1');
    component.formItems.set([{ productId: 'prod-1', quantity: 2 }]);
    component.itemsHasErrors.set(false);
    component.submitForm();

    expect(state.createMovement).toHaveBeenCalledWith({
      type: MovementType.PURCHASE_ENTRY,
      warehouseId: 'wh-1',
      supplierId: undefined,
      referenceDocument: undefined,
      observations: undefined,
      details: [{ productId: 'prod-1', quantity: 2 }],
    });
  });

  it('limpia todos los campos del formulario', () => {
    const { component } = setup();

    component.formType.set(MovementType.SALE_EXIT);
    component.formWarehouseId.set('wh-1');
    component.formSupplierId.set('sup-1');
    component.formReferenceDocument.set('FAC-001');
    component.formObservations.set('Nota');
    component.formItems.set([{ productId: 'prod-1', quantity: 1 }]);
    TestBed.tick();

    component.resetForm();
    TestBed.tick();

    expect(component.formType()).toBeNull();
    expect(component.formWarehouseId()).toBeNull();
    expect(component.formSupplierId()).toBeNull();
    expect(component.formReferenceDocument()).toBe('');
    expect(component.formObservations()).toBe('');
    expect(component.formItems()).toEqual([]);
    expect(component.isFormEmpty()).toBe(true);
    expect(state.clearErrors).toHaveBeenCalled();
  });

  it('resetea el formulario y muestra toast al registrar con éxito', () => {
    const { component } = setup();

    component.formType.set(MovementType.PURCHASE_ENTRY);
    component.formWarehouseId.set('wh-1');
    component.formItems.set([{ productId: 'prod-1', quantity: 3 }]);

    state.operationSuccess.set(1);
    TestBed.tick();

    expect(state.clearOperationSuccess).toHaveBeenCalled();
    expect(component.formType()).toBeNull();
    expect(component.formWarehouseId()).toBeNull();
    expect(component.formItems()).toEqual([]);
    expect(toastService.toasts().at(-1)).toMatchObject({
      type: 'success',
      message: 'Movimiento registrado exitosamente',
    });
  });

  it('muestra toast cuando el registro falla con error general', () => {
    setup();

    state.generalError.set('No hay stock suficiente para la salida');
    TestBed.tick();

    expect(toastService.toasts().at(-1)).toMatchObject({
      type: 'error',
      message: 'No hay stock suficiente para la salida',
    });
  });
});

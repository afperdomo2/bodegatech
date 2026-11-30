import { TestBed } from '@angular/core/testing';
import { ModalService } from '../../../../shared/services/modal.service';
import { AdminComponent } from './admin';
import type { User } from './admin';

describe('AdminComponent', () => {
  let modalService: ModalService;

  beforeEach(async () => {
    await TestBed.configureTestingModule({ imports: [AdminComponent] }).compileComponents();
    modalService = TestBed.inject(ModalService);
  });

  afterEach(() => {
    vi.restoreAllMocks();
  });

  function setup(): {
    fixture: ReturnType<typeof TestBed.createComponent<AdminComponent>>;
    component: AdminComponent;
    element: HTMLElement;
  } {
    const fixture = TestBed.createComponent(AdminComponent);
    fixture.detectChanges();
    return {
      fixture,
      component: fixture.componentInstance,
      element: fixture.nativeElement as HTMLElement,
    };
  }

  it('renderiza la tabla de usuarios y la configuración del sistema', () => {
    const { component, element } = setup();

    expect(component.paginatedUsers().length).toBe(4);
    expect(element.querySelectorAll('bt-data-table tbody tr').length).toBe(4);
    expect(element.textContent).toContain('Gestión de Usuarios');
    expect(element.textContent).toContain('Configuración del Sistema');
    expect(element.textContent).toContain('Admin User');
  });

  it('cambia la página actual del listado', () => {
    const { component } = setup();

    component.onPageChange(2);

    expect(component.currentPage()).toBe(2);
  });

  it('abre el modal de invitación con el formulario limpio', () => {
    const { component } = setup();

    component.userFormModel.set({ name: 'Previo', email: 'previo@test.com', role: 'Admin' });
    component.onInviteUserClick();

    expect(modalService.isOpen()).toBe(true);
    expect(modalService.title()).toBe('Invitar Usuario');
    expect(component.selectedUserId()).toBeNull();
    expect(component.userFormModel()).toEqual({ name: '', email: '', role: 'Editor' });
    expect(component.formError()).toBe('');
  });

  it('carga los datos frescos del usuario al abrir la edición', () => {
    const { component } = setup();
    const user = component.users()[1];

    component.onUserEditClick(user);

    expect(modalService.isOpen()).toBe(true);
    expect(modalService.title()).toBe('Editar Usuario');
    expect(component.selectedUserId()).toBe(user.id);
    expect(component.userFormModel()).toEqual({
      name: user.name,
      email: user.email,
      role: user.role,
    });
  });

  it('elimina el usuario seleccionado al confirmar el modal', () => {
    const { component } = setup();
    const user = component.users()[2];

    component.onUserDeleteClick(user);
    expect(modalService.title()).toBe('Confirmar eliminación');

    modalService.confirm();

    expect(component.users().some((item) => item.id === user.id)).toBe(false);
    expect(component.users().length).toBe(3);
    expect(modalService.isOpen()).toBe(false);
  });

  it('valida el formulario antes de crear un usuario', () => {
    const log = vi.spyOn(console, 'log').mockImplementation(() => undefined);
    const { component } = setup();

    component.onInviteUserClick();
    component.userFormModel.set({ name: 'Ana', email: 'correo-invalido', role: 'Editor' });

    modalService.confirm();

    expect(component.formError()).toBe('Email inválido');
    expect(component.users().length).toBe(4);

    component.onInviteUserClick();
    component.userFormModel.set({ name: 'Ana Torres', email: 'ana@bodegatech.com', role: 'Editor' });
    modalService.confirm();

    expect(component.users().length).toBe(5);
    expect(component.users().at(-1)?.name).toBe('Ana Torres');
    expect(component.currentPage()).toBe(1);
    expect(log).toHaveBeenCalledWith('User created:', expect.objectContaining({
      name: 'Ana Torres',
      email: 'ana@bodegatech.com',
      role: 'Editor',
    }));
  });

  it('actualiza la configuración y la guarda', () => {
    const log = vi.spyOn(console, 'log').mockImplementation(() => undefined);
    const { component } = setup();

    expect(component.companyName()).toBe('BodegaTech Inc.');
    expect(component.currency()).toBe('USD');

    component.onCompanyNameChange('ACME Ltda.');
    component.handleCurrencyChange({ target: { value: 'COP' } } as unknown as Event);
    component.onEmailToggle(false);
    component.onSmsToggle(true);
    component.onSaveConfiguration();

    expect(component.companyName()).toBe('ACME Ltda.');
    expect(component.currency()).toBe('COP');
    expect(component.emailNotifications()).toBe(false);
    expect(component.smsNotifications()).toBe(true);
    expect(log).toHaveBeenCalledWith('Saved configuration:', {
      companyName: 'ACME Ltda.',
      currency: 'COP',
      emailNotifications: false,
      smsNotifications: true,
    });
  });

  it('resuelve los colores e iconos de rol y estado', () => {
    const { component } = setup();
    const users: User[] = component.users();

    expect(component.getRoleColor('Admin')).toBe('bg-primary/10 text-primary');
    expect(component.getRoleColor('Editor')).toBe('bg-secondary/10 text-secondary');
    expect(component.getRoleColor('Viewer')).toBe('bg-surface-200 text-surface-600');
    expect(component.getStatusColor(users[0].status)).toBe('text-success');
    expect(component.getStatusColor(users[2].status)).toBe('text-surface-400');
    expect(component.getStatusIcon(users[0].status)).toBe('●');
    expect(component.getStatusIcon(users[2].status)).toBe('◯');
  });
});

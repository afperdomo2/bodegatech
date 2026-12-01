import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, Router } from '@angular/router';
import { of } from 'rxjs';
import { UsersComponent } from './users';
import { UserStateService } from '../../state/user-state.service';
import { ModalService } from '../../../../../shared/services/modal.service';
import { UserService } from '../../../../../core/services/user.service';
import { AuthService } from '../../../../../core/auth/auth.service';
import { pagedOk, ok } from '../../../../../../testing/fixtures';

describe('UsersComponent', () => {
  let userService: {
    getAll: ReturnType<typeof vi.fn>;
    getStats: ReturnType<typeof vi.fn>;
    getById: ReturnType<typeof vi.fn>;
    create: ReturnType<typeof vi.fn>;
    update: ReturnType<typeof vi.fn>;
    delete: ReturnType<typeof vi.fn>;
  };
  let queryParams: Record<string, string>;

  beforeEach(async () => {
    queryParams = {};
    userService = {
      getAll: vi.fn(() => of(pagedOk([]))),
      getStats: vi.fn(() => of(ok({ total: 0, active: 0, inactive: 0, deleted: 0 }))),
      getById: vi.fn(),
      create: vi.fn(),
      update: vi.fn(),
      delete: vi.fn(),
    };

    await TestBed.configureTestingModule({
      imports: [UsersComponent],
      providers: [
        UserStateService,
        { provide: UserService, useValue: userService },
        {
          provide: AuthService,
          useValue: {
            user: signal({
              id: 'admin-1',
              name: 'Admin',
              email: 'admin@example.com',
              roles: ['ADMIN'],
              isActive: true,
            }).asReadonly(),
          },
        },
        {
          provide: ActivatedRoute,
          useFactory: () => ({
            queryParamMap: of(convertToParamMap(queryParams)),
            snapshot: { queryParamMap: convertToParamMap(queryParams) },
          }),
        },
        { provide: Router, useValue: { navigate: vi.fn().mockResolvedValue(true) } },
      ],
    }).compileComponents();
  });

  function setup() {
    const fixture = TestBed.createComponent(UsersComponent);
    fixture.detectChanges();
    const element = fixture.nativeElement as HTMLElement;
    const router = TestBed.inject(Router) as unknown as { navigate: ReturnType<typeof vi.fn> };
    return { fixture, element, router };
  }

  it('renderiza la gestión de usuarios y el estado vacío', () => {
    const { element } = setup();

    const text = element.textContent ?? '';

    expect(text).toContain('Usuarios');
    expect(text).toContain('Nuevo usuario');
    expect(text).toContain('Aún no hay usuarios registrados');
    expect(userService.getAll).toHaveBeenCalled();
    expect(userService.getStats).toHaveBeenCalled();
  });

  it('abre el modal de creación con su template', () => {
    const fixture = TestBed.createComponent(UsersComponent);
    fixture.detectChanges();
    const modalService = TestBed.inject(ModalService);

    fixture.componentInstance.openCreate();

    expect(modalService.isOpen()).toBe(true);
    expect(modalService.template()).toBeTruthy();
  });

  it('muestra chips de los filtros activos y explica el estado vacío', () => {
    queryParams = { q: 'ana', role: 'ADMIN' };
    const { element } = setup();

    const text = element.textContent ?? '';

    expect(text).toContain('Rol: Administrador');
    expect(text).toContain('«ana»');
    expect(text).toContain('Sin resultados para «ana» con el rol Administrador');
  });

  it('limpia búsqueda y rol sin cambiar la vista', () => {
    queryParams = { q: 'ana', role: 'ADMIN', status: 'active' };
    const { element, router } = setup();

    const clearButton = Array.from(element.querySelectorAll('button')).find(
      (button) => button.textContent?.trim() === 'Limpiar filtros',
    );
    clearButton?.click();

    expect(router.navigate).toHaveBeenCalledWith(
      [],
      expect.objectContaining({ queryParams: { q: null, role: null, page: null } }),
    );
  });

  it('quita el filtro de rol desde su chip', () => {
    queryParams = { role: 'ADMIN' };
    const { element, router } = setup();

    const chipButton = element.querySelector(
      'button[aria-label="Quitar filtro de rol"]',
    ) as HTMLButtonElement;
    chipButton.click();

    expect(router.navigate).toHaveBeenCalledWith(
      [],
      expect.objectContaining({ queryParams: { role: null, page: null } }),
    );
  });

  it('espera el debounce antes de consultar y limpia de inmediato', () => {
    const fixture = TestBed.createComponent(UsersComponent);
    fixture.detectChanges();
    const component = fixture.componentInstance;
    const router = TestBed.inject(Router) as unknown as { navigate: ReturnType<typeof vi.fn> };

    vi.useFakeTimers();
    try {
      component.onSearch('an');
      component.onSearch('ana');
      expect(router.navigate).not.toHaveBeenCalled();

      vi.advanceTimersByTime(300);
      expect(router.navigate).toHaveBeenCalledTimes(1);
      expect(router.navigate).toHaveBeenCalledWith(
        [],
        expect.objectContaining({ queryParams: { q: 'ana', page: null } }),
      );

      component.onSearch('');
      expect(router.navigate).toHaveBeenCalledTimes(2);
    } finally {
      vi.useRealTimers();
    }
  });
});

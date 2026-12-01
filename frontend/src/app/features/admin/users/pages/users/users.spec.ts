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
    resetPassword: ReturnType<typeof vi.fn>;
    delete: ReturnType<typeof vi.fn>;
  };

  beforeEach(async () => {
    userService = {
      getAll: vi.fn(() => of(pagedOk([]))),
      getStats: vi.fn(() => of(ok({ total: 0, active: 0, inactive: 0, deleted: 0 }))),
      getById: vi.fn(),
      create: vi.fn(),
      update: vi.fn(),
      resetPassword: vi.fn(),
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
          useValue: {
            queryParamMap: of(convertToParamMap({})),
            snapshot: { queryParamMap: convertToParamMap({}) },
          },
        },
        { provide: Router, useValue: { navigate: vi.fn().mockResolvedValue(true) } },
      ],
    }).compileComponents();
  });

  it('renderiza la gestión de usuarios y el estado vacío', () => {
    const fixture = TestBed.createComponent(UsersComponent);
    fixture.detectChanges();

    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';

    expect(text).toContain('Usuarios');
    expect(text).toContain('Nuevo usuario');
    expect(text).toContain('No hay usuarios registrados');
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
});

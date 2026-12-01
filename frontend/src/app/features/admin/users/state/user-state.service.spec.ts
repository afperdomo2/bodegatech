import { TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { UserStateService } from './user-state.service';
import { UserService } from '../../../../core/services/user.service';
import { ok } from '../../../../../testing/fixtures';
import type { UserSummaryDto } from '../../../../core/models/user.models';

describe('UserStateService', () => {
  let state: UserStateService;
  let userService: {
    getAll: ReturnType<typeof vi.fn>;
    getStats: ReturnType<typeof vi.fn>;
    getById: ReturnType<typeof vi.fn>;
    create: ReturnType<typeof vi.fn>;
    update: ReturnType<typeof vi.fn>;
    resetPassword: ReturnType<typeof vi.fn>;
    delete: ReturnType<typeof vi.fn>;
  };

  const user: UserSummaryDto = {
    id: 'user-1',
    name: 'Ana',
    email: 'ana@example.com',
    roles: ['OPERADOR'],
    isActive: true,
    lastLoginAt: null,
    createdAt: '2026-11-30T12:00:00',
    deletedAt: null,
  };

  beforeEach(() => {
    userService = {
      getAll: vi.fn(),
      getStats: vi.fn(),
      getById: vi.fn(),
      create: vi.fn(),
      update: vi.fn(),
      resetPassword: vi.fn(),
      delete: vi.fn(),
    };
    TestBed.configureTestingModule({
      providers: [UserStateService, { provide: UserService, useValue: userService }],
    });
    state = TestBed.inject(UserStateService);
  });

  it('loadUsers actualiza items y paginación', () => {
    userService.getAll.mockReturnValue(
      of(
        ok({
          items: [user],
          totalElements: 1,
          totalPages: 1,
          currentPage: 1,
          pageSize: 10,
          isLast: true,
        }),
      ),
    );

    state.loadUsers(1, 10, 'createdAt', 'desc', null, null, '', false);

    expect(state.items()).toEqual([user]);
    expect(state.totalElements()).toBe(1);
    expect(state.isLoading()).toBe(false);
  });

  it('loadUsers expone el error de la API', () => {
    userService.getAll.mockReturnValue(throwError(() => ({ status: 500, message: 'Error' })));

    state.loadUsers();

    expect(state.generalError()).toBe('Error');
    expect(state.isLoading()).toBe(false);
  });

  it('create, update y resetPassword incrementan operationSuccess', () => {
    userService.create.mockReturnValue(of(ok(user)));
    userService.update.mockReturnValue(of(ok(user)));
    userService.resetPassword.mockReturnValue(of(void 0));

    state.create({
      name: 'Ana',
      email: 'ana@example.com',
      password: 'Secret123!',
      roles: ['OPERADOR'],
      isActive: true,
    });
    state.update('user-1', { isActive: false });
    state.resetPassword('user-1', { newPassword: 'Nueva123!' });

    expect(state.operationSuccess()).toBe(3);
  });

  it('delete quita el usuario del listado', () => {
    userService.getAll.mockReturnValue(
      of(
        ok({
          items: [user],
          totalElements: 1,
          totalPages: 1,
          currentPage: 1,
          pageSize: 10,
          isLast: true,
        }),
      ),
    );
    state.loadUsers();
    userService.delete.mockReturnValue(of(void 0));

    state.delete('user-1');

    expect(state.items()).toEqual([]);
    expect(state.totalElements()).toBe(0);
    expect(state.operationSuccess()).toBe(1);
  });

  it('loadById carga el detalle y clearErrors lo limpia', () => {
    userService.getById.mockReturnValue(of(ok({ ...user, updatedAt: '', version: 0 })));

    state.loadById('user-1');
    expect(state.selectedDetail()?.id).toBe('user-1');

    state.clearErrors();
    expect(state.selectedDetail()).toBeNull();
  });
});

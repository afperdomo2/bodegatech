import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { UserService } from './user.service';
import { ApiService } from './api';
import { mockApiService } from '../../../testing/mocks';
import { ok } from '../../../testing/fixtures';
import type { UserDetail, UserStatsDto, UserSummaryDto } from '../models/user.models';

describe('UserService', () => {
  let service: UserService;
  let api: ReturnType<typeof mockApiService>;

  const summary: UserSummaryDto = {
    id: 'user-1',
    name: 'Ana',
    email: 'ana@example.com',
    roles: ['OPERADOR'],
    isActive: true,
    lastLoginAt: null,
    createdAt: '2026-11-30T12:00:00',
    deletedAt: null,
  };

  const detail: UserDetail = {
    ...summary,
    updatedAt: '2026-11-30T12:00:00',
    version: 0,
  };

  const stats: UserStatsDto = { total: 1, active: 1, inactive: 0, deleted: 0 };

  beforeEach(() => {
    api = mockApiService();
    TestBed.configureTestingModule({
      providers: [UserService, { provide: ApiService, useValue: api }],
    });
    service = TestBed.inject(UserService);
  });

  it('getAll envía paginación, filtros y orden', () => {
    api.get.mockReturnValue(
      of(
        ok({
          items: [],
          totalElements: 0,
          totalPages: 0,
          currentPage: 1,
          pageSize: 10,
          isLast: true,
        }),
      ),
    );

    service.getAll(2, 25, 'name', 'asc', true, 'ADMIN', 'ana', true).subscribe();

    expect(api.get).toHaveBeenCalledWith(
      '/users?page=2&size=25&sortBy=name&direction=ASC&isActive=true&role=ADMIN&q=ana&deleted=true',
    );
  });

  it('getStats consulta los conteos', () => {
    api.get.mockReturnValue(of(ok(stats)));

    service.getStats().subscribe();

    expect(api.get).toHaveBeenCalledWith('/users/stats');
  });

  it('getById consulta el detalle', () => {
    api.get.mockReturnValue(of(ok(detail)));

    service.getById('user-1').subscribe();

    expect(api.get).toHaveBeenCalledWith('/users/user-1');
  });

  it('create hace POST del request', () => {
    const request = {
      name: 'Ana',
      email: 'ana@example.com',
      password: 'Secret123!',
      roles: ['OPERADOR'] as const,
      isActive: true,
    };
    api.post.mockReturnValue(of(ok(summary)));

    service.create({ ...request, roles: [...request.roles] }).subscribe();

    expect(api.post).toHaveBeenCalledWith('/users', { ...request, roles: ['OPERADOR'] });
  });

  it('update hace PATCH parcial', () => {
    api.patch.mockReturnValue(of(ok(summary)));

    service.update('user-1', { isActive: false }).subscribe();

    expect(api.patch).toHaveBeenCalledWith('/users/user-1', { isActive: false });
  });

  it('resetPassword hace PATCH del endpoint de contraseña', () => {
    api.patch.mockReturnValue(of(void 0));

    service.resetPassword('user-1', { newPassword: 'Nueva123!' }).subscribe();

    expect(api.patch).toHaveBeenCalledWith('/users/user-1/password', {
      newPassword: 'Nueva123!',
    });
  });

  it('delete hace DELETE por id', () => {
    api.delete.mockReturnValue(of(void 0));

    service.delete('user-1').subscribe();

    expect(api.delete).toHaveBeenCalledWith('/users/user-1');
  });
});

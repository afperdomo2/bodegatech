import { Injectable, inject } from '@angular/core';
import { ApiService } from './api';
import type { ApiResponse, PagedResponse } from '../models/api.models';
import type { UserDetail, UserDto, UserStatsDto, UserSummaryDto } from '../models/user.models';
import type {
  CreateUserRequest,
  ResetPasswordRequest,
  UpdateUserRequest,
} from '../models/requests/user.requests';
import type { UserRole } from '../models/auth.models';

@Injectable({
  providedIn: 'root',
})
export class UserService {
  private api = inject(ApiService);

  getAll(
    page = 1,
    size = 10,
    sortBy = 'createdAt',
    direction: 'asc' | 'desc' = 'desc',
    isActive: boolean | null = null,
    role: UserRole | null = null,
    search = '',
    deletedOnly = false,
  ) {
    const params = new URLSearchParams({
      page: String(page),
      size: String(size),
      sortBy,
      direction: direction.toUpperCase(),
    });
    if (isActive !== null) {
      params.set('isActive', String(isActive));
    }
    if (role) {
      params.set('role', role);
    }
    if (search.trim()) {
      params.set('q', search.trim());
    }
    if (deletedOnly) {
      params.set('deleted', 'true');
    }

    return this.api.get<ApiResponse<PagedResponse<UserSummaryDto>>>(`/users?${params.toString()}`);
  }

  getStats() {
    return this.api.get<ApiResponse<UserStatsDto>>('/users/stats');
  }

  getById(id: string) {
    return this.api.get<ApiResponse<UserDetail>>(`/users/${id}`);
  }

  create(request: CreateUserRequest) {
    return this.api.post<ApiResponse<UserDto>>('/users', request);
  }

  update(id: string, request: UpdateUserRequest) {
    return this.api.patch<ApiResponse<UserDto>>(`/users/${id}`, request);
  }

  resetPassword(id: string, request: ResetPasswordRequest) {
    return this.api.patch<void>(`/users/${id}/password`, request);
  }

  delete(id: string) {
    return this.api.delete<void>(`/users/${id}`);
  }
}

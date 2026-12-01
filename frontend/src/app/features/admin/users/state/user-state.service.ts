import { computed, inject, Injectable, signal } from '@angular/core';
import { finalize } from 'rxjs';
import { UserService } from '../../../../core/services/user.service';
import type { UserDetail, UserStatsDto, UserSummaryDto } from '../../../../core/models/user.models';
import type {
  CreateUserRequest,
  ResetPasswordRequest,
  UpdateUserRequest,
} from '../../../../core/models/requests/user.requests';
import type { AppError } from '../../../../core/models/api.models';
import type { UserRole } from '../../../../core/models/auth.models';
import type { SortDirection } from '../../../../core/utils/query-params.utils';

@Injectable({
  providedIn: 'root',
})
export class UserStateService {
  private userService = inject(UserService);

  private _items = signal<UserSummaryDto[]>([]);
  private _isLoading = signal(false);
  private _isSaving = signal(false);
  private _isDeleting = signal(false);
  private _currentPage = signal(1);
  private _pageSize = signal(10);
  private _totalElements = signal(0);
  private _totalPages = signal(0);
  private _stats = signal<UserStatsDto | null>(null);

  private _fieldErrors = signal<Record<string, string>>({});
  private _generalError = signal<string | null>(null);
  private _operationSuccess = signal(0);

  private _selectedDetail = signal<UserDetail | null>(null);
  private _isLoadingDetail = signal(false);

  readonly items = this._items.asReadonly();
  readonly isLoading = this._isLoading.asReadonly();
  readonly isSaving = this._isSaving.asReadonly();
  readonly isDeleting = this._isDeleting.asReadonly();
  readonly currentPage = this._currentPage.asReadonly();
  readonly pageSize = this._pageSize.asReadonly();
  readonly totalElements = this._totalElements.asReadonly();
  readonly totalPages = this._totalPages.asReadonly();
  readonly stats = this._stats.asReadonly();
  readonly fieldErrors = this._fieldErrors.asReadonly();
  readonly generalError = this._generalError.asReadonly();
  readonly operationSuccess = this._operationSuccess.asReadonly();
  readonly selectedDetail = this._selectedDetail.asReadonly();
  readonly isLoadingDetail = this._isLoadingDetail.asReadonly();

  readonly isEmpty = computed(() => this._items().length === 0 && !this._isLoading());
  readonly hasError = computed(
    () => this._generalError() !== null || Object.keys(this._fieldErrors()).length > 0,
  );

  loadUsers(
    page = 1,
    pageSize = 10,
    sortBy = 'createdAt',
    direction: SortDirection = 'desc',
    isActive: boolean | null = null,
    role: UserRole | null = null,
    search = '',
    includeDeleted = false,
  ): void {
    this._isLoading.set(true);
    this._generalError.set(null);

    this.userService
      .getAll(page, pageSize, sortBy, direction, isActive, role, search, includeDeleted)
      .subscribe({
        next: (response) => {
          this._items.set(response.data.items);
          this._currentPage.set(response.data.currentPage);
          this._pageSize.set(response.data.pageSize);
          this._totalElements.set(response.data.totalElements);
          this._totalPages.set(response.data.totalPages);
          this._isLoading.set(false);
        },
        error: (error: AppError) => {
          this._generalError.set(error.message);
          this._isLoading.set(false);
        },
      });
  }

  loadStats(): void {
    this.userService.getStats().subscribe({
      next: (response) => this._stats.set(response.data),
      error: () => this._stats.set(null),
    });
  }

  loadById(id: string): void {
    this._isLoadingDetail.set(true);
    this._selectedDetail.set(null);
    this._generalError.set(null);

    this.userService.getById(id).subscribe({
      next: (response) => {
        this._selectedDetail.set(response.data);
        this._isLoadingDetail.set(false);
      },
      error: (error: AppError) => {
        this._generalError.set(error.message);
        this._isLoadingDetail.set(false);
      },
    });
  }

  create(request: CreateUserRequest): void {
    if (this._isSaving()) return;
    this._isSaving.set(true);
    this.clearErrors();

    this.userService
      .create(request)
      .pipe(finalize(() => this._isSaving.set(false)))
      .subscribe({
        next: () => this._operationSuccess.update((value) => value + 1),
        error: (error: AppError) => this.setError(error),
      });
  }

  update(id: string, request: UpdateUserRequest): void {
    if (this._isSaving()) return;
    this._isSaving.set(true);
    this.clearErrors();

    this.userService
      .update(id, request)
      .pipe(finalize(() => this._isSaving.set(false)))
      .subscribe({
        next: () => this._operationSuccess.update((value) => value + 1),
        error: (error: AppError) => this.setError(error),
      });
  }

  resetPassword(id: string, request: ResetPasswordRequest): void {
    if (this._isSaving()) return;
    this._isSaving.set(true);
    this.clearErrors();

    this.userService
      .resetPassword(id, request)
      .pipe(finalize(() => this._isSaving.set(false)))
      .subscribe({
        next: () => this._operationSuccess.update((value) => value + 1),
        error: (error: AppError) => this.setError(error),
      });
  }

  delete(id: string): void {
    if (this._isDeleting()) return;
    this._isDeleting.set(true);
    this.clearErrors();

    this.userService
      .delete(id)
      .pipe(finalize(() => this._isDeleting.set(false)))
      .subscribe({
        next: () => {
          this._items.update((items) => items.filter((item) => item.id !== id));
          this._totalElements.update((total) => Math.max(0, total - 1));
          this._operationSuccess.update((value) => value + 1);
        },
        error: (error: AppError) => this.setError(error),
      });
  }

  clearErrors(): void {
    this._fieldErrors.set({});
    this._generalError.set(null);
    this._selectedDetail.set(null);
  }

  private setError(error: AppError): void {
    if (error.fieldErrors) {
      this._fieldErrors.set(error.fieldErrors);
    }
    this._generalError.set(error.message);
  }
}

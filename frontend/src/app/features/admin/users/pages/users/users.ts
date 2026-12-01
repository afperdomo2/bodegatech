import { DatePipe } from '@angular/common';
import {
  ChangeDetectionStrategy,
  Component,
  computed,
  DestroyRef,
  effect,
  inject,
  signal,
  type TemplateRef,
  untracked,
  ViewChild,
} from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { ActivatedRoute, Router } from '@angular/router';
import type { UserRole } from '../../../../../core/models/auth.models';
import type { UserDetail, UserSummaryDto } from '../../../../../core/models/user.models';
import {
  parsePage,
  parseSortDirection,
  parseSortField,
  updateTableQueryParams,
} from '../../../../../core/utils/query-params.utils';
import {
  USER_ROLE_OPTIONS,
  getUserRoleLabel,
} from '../../../../../core/constants/user-role.constants';
import type { UserRoleOption } from '../../../../../core/constants/user-role.constants';
import { AuthService } from '../../../../../core/auth/auth.service';
import { Button } from '../../../../../shared/components/button/button';
import {
  DataTable,
  type DataTableColumn,
  type TableSortEvent,
} from '../../../../../shared/components/data-table/data-table';
import { BtCellDirective } from '../../../../../shared/components/data-table/data-table-cell.directive';
import {
  DropdownMenu,
  type DropdownMenuItem,
} from '../../../../../shared/components/dropdown-menu/dropdown-menu';
import { PageHeader } from '../../../../../shared/components/page-header/page-header';
import { SearchInput } from '../../../../../shared/components/search-input/search-input';
import {
  SegmentedControl,
  type SegmentedOption,
} from '../../../../../shared/components/segmented-control/segmented-control';
import { ModalService } from '../../../../../shared/services/modal.service';
import { ToastService } from '../../../../../shared/services/toast.service';
import { UserStateService } from '../../state/user-state.service';
import { UserCreateModalComponent } from '../../components/user-create-modal/user-create-modal.component';
import { UserEditModalComponent } from '../../components/user-edit-modal/user-edit-modal.component';

const USER_SORT_FIELDS = ['createdAt', 'name', 'email', 'lastLoginAt'] as const;
const SEARCH_DEBOUNCE_MS = 300;
type UserStatusFilter = 'all' | 'active' | 'inactive' | 'deleted';
type PendingAction = 'create' | 'edit' | 'delete' | 'toggle' | null;

function parseUserStatus(value: string | null): UserStatusFilter {
  return value === 'active' || value === 'inactive' || value === 'deleted' ? value : 'all';
}

function parseUserRole(value: string | null): UserRole | null {
  return value === 'ADMIN' || value === 'OPERADOR' ? value : null;
}

@Component({
  selector: 'bt-users',
  standalone: true,
  imports: [
    DatePipe,
    PageHeader,
    Button,
    DataTable,
    BtCellDirective,
    SegmentedControl,
    DropdownMenu,
    SearchInput,
    UserCreateModalComponent,
    UserEditModalComponent,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './users.html',
  styleUrl: './users.scss',
})
export class UsersComponent {
  protected state = inject(UserStateService);
  protected modalService = inject(ModalService);
  private toast = inject(ToastService);
  private auth = inject(AuthService);
  private route = inject(ActivatedRoute);
  private router = inject(Router);
  private destroyRef = inject(DestroyRef);

  private searchTimer: ReturnType<typeof setTimeout> | null = null;
  private pendingSearch = '';

  @ViewChild(UserCreateModalComponent) createModal!: UserCreateModalComponent;
  @ViewChild(UserEditModalComponent) editModal!: UserEditModalComponent;
  @ViewChild('deleteModal') deleteModal!: TemplateRef<unknown>;
  @ViewChild('toggleModal') toggleModal!: TemplateRef<unknown>;

  readonly selectedUser = signal<UserSummaryDto | null>(null);
  readonly pendingAction = signal<PendingAction>(null);

  private readonly queryParams = toSignal(this.route.queryParamMap, { requireSync: true });
  readonly page = computed(() => parsePage(this.queryParams().get('page')));
  readonly status = computed(() => parseUserStatus(this.queryParams().get('status')));
  readonly role = computed(() => parseUserRole(this.queryParams().get('role')));
  readonly sortField = computed(() =>
    parseSortField(this.queryParams().get('sort'), USER_SORT_FIELDS, 'createdAt'),
  );
  readonly sortDirection = computed(() => parseSortDirection(this.queryParams().get('dir')));
  readonly search = computed(() => this.queryParams().get('q')?.trim() ?? '');
  readonly deletedOnly = computed(() => this.status() === 'deleted');
  readonly isActiveFilter = computed(() => {
    if (this.status() === 'active') return true;
    if (this.status() === 'inactive') return false;
    return null;
  });

  readonly sortValue = computed(() => `${this.sortField()}:${this.sortDirection()}`);
  readonly headerSortField = computed(() => {
    const params = this.queryParams();
    return params.has('sort') || params.has('dir') ? this.sortField() : '';
  });

  readonly sortItems: DropdownMenuItem[] = [
    { value: 'createdAt:desc', label: 'Recientes', icon: 'schedule' },
    { value: 'createdAt:asc', label: 'Antiguos', icon: 'history' },
    { value: 'name:asc', label: 'Nombre A-Z', icon: 'sort_by_alpha' },
    { value: 'name:desc', label: 'Nombre Z-A', icon: 'sort_by_alpha' },
    { value: 'email:asc', label: 'Email A-Z', icon: 'sort_by_alpha' },
    { value: 'lastLoginAt:desc', label: 'Último acceso', icon: 'login' },
  ];

  readonly sortLabel = computed(
    () => `Orden: ${this.sortItems.find((item) => item.value === this.sortValue())?.label ?? ''}`,
  );

  readonly roleItems: DropdownMenuItem[] = [
    { value: '', label: 'Todos los roles', icon: 'groups' },
    ...USER_ROLE_OPTIONS.map((option: UserRoleOption) => ({
      value: option.value,
      label: option.label,
      icon: 'badge',
    })),
  ];

  readonly roleFilterLabel = computed(() => {
    const role = this.role();
    return `Rol: ${role ? getUserRoleLabel(role) : 'Todos'}`;
  });

  readonly hasActiveFilters = computed(() => !!this.search() || !!this.role());

  readonly statusOptions = computed<SegmentedOption[]>(() => {
    const stats = this.state.stats();
    return [
      { value: 'all', label: 'Todos', icon: 'groups', count: stats?.total },
      { value: 'active', label: 'Activos', icon: 'check_circle', count: stats?.active },
      { value: 'inactive', label: 'Inactivos', icon: 'pause_circle', count: stats?.inactive },
      { value: 'deleted', label: 'Eliminados', icon: 'delete', count: stats?.deleted },
    ];
  });

  readonly emptyMessage = computed(() => {
    switch (this.status()) {
      case 'active':
        return 'No hay usuarios activos';
      case 'inactive':
        return 'No hay usuarios inactivos';
      case 'deleted':
        return 'No hay usuarios eliminados';
      default:
        return 'Aún no hay usuarios registrados';
    }
  });

  readonly emptyDescription = computed(() => {
    const search = this.search();
    const role = this.role();
    if (search && role) {
      return `Sin resultados para «${search}» con el rol ${getUserRoleLabel(role)}`;
    }
    if (search) {
      return `Sin resultados para «${search}»`;
    }
    if (role) {
      return `Sin resultados con el rol ${getUserRoleLabel(role)}`;
    }
    return this.emptyMessage();
  });

  readonly tableColumns: DataTableColumn[] = [
    {
      key: 'name',
      label: 'Usuario',
      type: 'stacked',
      subtitleKey: 'email',
      align: 'left',
      sortKey: 'name',
    },
    { key: 'roles', label: 'Roles', align: 'left' },
    { key: 'status', label: 'Estado', align: 'center' },
    { key: 'lastLoginAt', label: 'Último acceso', align: 'left', sortKey: 'lastLoginAt' },
    { key: 'actions', label: 'Acciones', align: 'center', width: '140px' },
  ];

  constructor() {
    this.destroyRef.onDestroy(() => this.clearSearchTimer());

    effect(() => {
      const page = this.page();
      const status = this.status();
      const role = this.role();
      const sortBy = this.sortField();
      const direction = this.sortDirection();
      const search = this.search();

      untracked(() => {
        this.state.loadUsers(
          page,
          this.state.pageSize(),
          sortBy,
          direction,
          this.isActiveFilter(),
          role,
          search,
          status === 'deleted',
        );
      });
    });

    effect(() => {
      // Los conteos de las tabs son globales por estado: no dependen de búsqueda,
      // rol, orden ni página, así que solo se cargan al iniciar (y tras CRUD/refresh).
      untracked(() => this.state.loadStats());
    });

    effect(() => {
      if (this.state.operationSuccess() === 0) return;
      const action = this.pendingAction();
      untracked(() => {
        this.modalService.close();
        this.reload();
        this.state.loadStats();
        this.pendingAction.set(null);
        if (action) {
          this.toast.success(this.successMessage(action));
        }
      });
    });

    effect(() => {
      if (!this.modalService.isOpen()) {
        this.state.clearErrors();
        this.selectedUser.set(null);
      }
    });

    effect(() => {
      const error = this.state.generalError();
      if (error) {
        this.toast.error(error);
      }
    });
  }

  isSelf(user: UserSummaryDto | UserDetail | null): boolean {
    return !!user && user.email.toLowerCase() === (this.auth.user()?.email ?? '').toLowerCase();
  }

  roleClass(role: UserRole): string {
    return role === 'ADMIN' ? 'bg-primary/10 text-primary' : 'bg-secondary/10 text-secondary';
  }

  roleLabel(role: UserRole): string {
    return getUserRoleLabel(role);
  }

  statusLabel(user: UserSummaryDto): string {
    if (user.deletedAt) return 'Eliminado';
    return user.isActive ? 'Activo' : 'Inactivo';
  }

  statusClass(user: UserSummaryDto): string {
    if (user.deletedAt) return 'bg-error/10 text-error';
    return user.isActive ? 'bg-success/10 text-success' : 'bg-warning/10 text-amber-900';
  }

  openCreate(): void {
    this.state.clearErrors();
    this.modalService.open({
      title: 'Nuevo usuario',
      template: this.createModal.templateRef,
      size: 'lg',
      onConfirm: () => this.confirmCreate(),
      onCancel: () => undefined,
      isLoading: () => this.state.isSaving(),
    });
  }

  confirmCreate(): false | void {
    const form = this.createModal.form;
    if (!form) return false;
    form.markAllTouched();
    if (!form.isValid()) return false;

    const values = form.getValues();
    this.pendingAction.set('create');
    this.state.create({
      name: values.name,
      email: values.email,
      password: values.password,
      roles: values.roles,
      isActive: values.isActive,
    });
    return false;
  }

  openEdit(user: UserSummaryDto): void {
    this.state.clearErrors();
    this.selectedUser.set(user);
    this.state.loadById(user.id);
    this.modalService.open({
      title: 'Editar usuario',
      template: this.editModal.templateRef,
      size: 'lg',
      onConfirm: () => this.confirmEdit(),
      onCancel: () => undefined,
      isLoading: () => this.state.isSaving() || this.state.isLoadingDetail(),
    });
  }

  confirmEdit(): false | void {
    const form = this.editModal.form;
    const user = this.selectedUser();
    if (!form || !user) return false;
    form.markAllTouched();
    if (!form.isValid()) return false;

    const values = form.getValues();
    this.pendingAction.set('edit');
    this.state.update(user.id, {
      name: values.name,
      email: values.email,
      roles: values.roles,
      isActive: values.isActive,
    });
    return false;
  }

  openDelete(user: UserSummaryDto): void {
    this.selectedUser.set(user);
    this.modalService.open({
      title: 'Eliminar usuario',
      template: this.deleteModal,
      size: 'md',
      onConfirm: () => this.confirmDelete(),
      onCancel: () => undefined,
      isLoading: () => this.state.isDeleting(),
    });
  }

  confirmDelete(): false | void {
    const user = this.selectedUser();
    if (!user) return false;
    this.pendingAction.set('delete');
    this.state.delete(user.id);
    return false;
  }

  openToggleActive(user: UserSummaryDto): void {
    this.selectedUser.set(user);
    this.modalService.open({
      title: user.isActive ? 'Desactivar usuario' : 'Reactivar usuario',
      template: this.toggleModal,
      size: 'md',
      onConfirm: () => this.confirmToggleActive(),
      onCancel: () => undefined,
      isLoading: () => this.state.isSaving(),
    });
  }

  confirmToggleActive(): false | void {
    const user = this.selectedUser();
    if (!user) return false;
    this.pendingAction.set('toggle');
    this.state.update(user.id, { isActive: !user.isActive });
    return false;
  }

  onStatusChange(value: string): void {
    updateTableQueryParams(this.router, this.route, {
      status: value === 'all' ? null : value,
      page: null,
    });
  }

  onRoleChange(value: string): void {
    updateTableQueryParams(this.router, this.route, {
      role: value || null,
      page: null,
    });
  }

  onSortChange(event: TableSortEvent | string): void {
    if (typeof event === 'string') {
      const [sort, dir] = event.split(':');
      updateTableQueryParams(this.router, this.route, {
        sort: sort === 'createdAt' && dir === 'desc' ? null : sort,
        dir: dir === 'desc' ? null : dir,
        page: null,
      });
      return;
    }

    updateTableQueryParams(this.router, this.route, {
      sort: event.direction ? event.field : null,
      dir: event.direction === 'asc' ? 'asc' : null,
      page: null,
    });
  }

  onPageChange(page: number): void {
    updateTableQueryParams(this.router, this.route, {
      page: page <= 1 ? null : page,
    });
  }

  onSearch(value: string): void {
    this.clearSearchTimer();
    if (!value.trim()) {
      this.commitSearch('');
      return;
    }

    this.pendingSearch = value;
    this.searchTimer = setTimeout(() => {
      this.searchTimer = null;
      this.commitSearch(this.pendingSearch);
    }, SEARCH_DEBOUNCE_MS);
  }

  /** Fuerza la búsqueda pendiente al pulsar Enter o al salir del campo. */
  flushSearch(): void {
    if (this.searchTimer === null) return;
    this.clearSearchTimer();
    this.commitSearch(this.pendingSearch);
  }

  clearFilters(): void {
    updateTableQueryParams(this.router, this.route, {
      q: null,
      role: null,
      page: null,
    });
  }

  showAllUsers(): void {
    updateTableQueryParams(this.router, this.route, {
      status: null,
      page: null,
    });
  }

  refresh(): void {
    this.reload();
    this.state.loadStats();
  }

  private commitSearch(value: string): void {
    this.pendingSearch = '';
    updateTableQueryParams(this.router, this.route, {
      q: value.trim() || null,
      page: null,
    });
  }

  private clearSearchTimer(): void {
    if (this.searchTimer !== null) {
      clearTimeout(this.searchTimer);
      this.searchTimer = null;
    }
  }

  private reload(): void {
    this.state.loadUsers(
      this.page(),
      this.state.pageSize(),
      this.sortField(),
      this.sortDirection(),
      this.isActiveFilter(),
      this.role(),
      this.search(),
      this.deletedOnly(),
    );
  }

  private successMessage(action: PendingAction): string {
    switch (action) {
      case 'create':
        return 'Usuario creado correctamente';
      case 'edit':
        return 'Usuario actualizado correctamente';
      case 'delete':
        return 'Usuario eliminado correctamente';
      case 'toggle':
        return 'Estado del usuario actualizado';
      default:
        return 'Operación completada';
    }
  }
}

import { CommonModule } from '@angular/common';
import {
  ChangeDetectionStrategy,
  Component,
  computed,
  effect,
  inject,
  signal,
  type TemplateRef,
  untracked,
  ViewChild,
} from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { ActivatedRoute, Router } from '@angular/router';
import type {
  CategoryDto,
  CreateCategoryRequest,
  UpdateCategoryRequest,
} from '../../../../../core/models/category.models';
import {
  parsePage,
  parseSortDirection,
  parseSortField,
  parseStatus,
  statusToIsActive,
  updateTableQueryParams,
} from '../../../../../core/utils/query-params.utils';
import {
  DataTable,
  type DataTableColumn,
  type TableSortEvent,
} from '../../../../../shared/components/data-table/data-table';
import { BtCellDirective } from '../../../../../shared/components/data-table/data-table-cell.directive';
import { PageHeader } from '../../../../../shared/components/page-header/page-header';
import { Button } from '../../../../../shared/components/button/button';
import {
  SegmentedControl,
  type SegmentedOption,
} from '../../../../../shared/components/segmented-control/segmented-control';
import {
  DropdownMenu,
  type DropdownMenuItem,
} from '../../../../../shared/components/dropdown-menu/dropdown-menu';
import { ToggleSwitchComponent } from '../../../../../core/components/toggle-switch.component';
import { ModalService } from '../../../../../shared/services/modal.service';
import { ToastService } from '../../../../../shared/services/toast.service';
import { CategoryStateService } from '../../state/category-state.service';
import { AuthService } from '../../../../../core/auth/auth.service';

const CATEGORY_SORT_FIELDS = ['createdAt', 'name'] as const;

@Component({
  selector: 'bt-categories',
  standalone: true,
  imports: [
    CommonModule,
    PageHeader,
    Button,
    DataTable,
    BtCellDirective,
    SegmentedControl,
    DropdownMenu,
    ToggleSwitchComponent,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './categories.html',
  styleUrl: './categories.scss',
})
export class CategoriesComponent {
  protected state = inject(CategoryStateService);
  protected modalService = inject(ModalService);
  protected toastService = inject(ToastService);
  private auth = inject(AuthService);

  readonly canWrite = computed(() => this.auth.can('categories:write'));

  private route = inject(ActivatedRoute);
  private router = inject(Router);

  @ViewChild('createModalTemplate') createModalTemplate!: TemplateRef<Record<string, never>>;
  @ViewChild('editModalTemplate') editModalTemplate!: TemplateRef<Record<string, never>>;
  @ViewChild('deleteModalTemplate') deleteModalTemplate!: TemplateRef<Record<string, never>>;

  formName = signal('');
  formDescription = signal('');
  editingIsActive = signal(true);
  nameTouched = signal(false);
  descriptionTouched = signal(false);
  selectedCategory = signal<CategoryDto | null>(null);
  pendingAction = signal<'create' | 'edit' | 'delete' | null>(null);

  private queryParams = toSignal(this.route.queryParamMap, { requireSync: true });
  readonly isActiveFilter = computed(() => parseStatus(this.queryParams().get('status')));
  readonly page = computed(() => parsePage(this.queryParams().get('page')));
  readonly sortField = computed(() =>
    parseSortField(this.queryParams().get('sort'), CATEGORY_SORT_FIELDS, 'createdAt'),
  );
  readonly sortDirection = computed(() => parseSortDirection(this.queryParams().get('dir')));
  readonly sortValue = computed(() => `${this.sortField()}:${this.sortDirection()}`);
  readonly headerSortField = computed(() => {
    const params = this.queryParams();
    return params.has('sort') || params.has('dir') ? this.sortField() : '';
  });

  readonly sortItems: DropdownMenuItem[] = [
    { value: 'createdAt:desc', label: 'Más recientes', icon: 'schedule' },
    { value: 'createdAt:asc', label: 'Más antiguos', icon: 'history' },
    { value: 'name:asc', label: 'Nombre (A-Z)', icon: 'sort_by_alpha' },
    { value: 'name:desc', label: 'Nombre (Z-A)', icon: 'sort_by_alpha' },
  ];

  readonly sortLabel = computed(
    () => this.sortItems.find((item) => item.value === this.sortValue())?.label ?? 'Ordenar',
  );

  readonly statusOptions = computed<SegmentedOption[]>(() => {
    const stats = this.state.stats();
    return [
      { value: 'all', label: 'Todos', icon: 'apps', count: stats?.total },
      { value: 'active', label: 'Activos', icon: 'check_circle', count: stats?.active },
      { value: 'inactive', label: 'Inactivos', icon: 'pause_circle', count: stats?.inactive },
    ];
  });

  readonly statusChipLabel = computed(() =>
    this.isActiveFilter() === 'active' ? 'Activos' : 'Inactivos',
  );

  readonly emptyMessage = computed(() => {
    switch (this.isActiveFilter()) {
      case 'active':
        return 'No hay categorías activas';
      case 'inactive':
        return 'No hay categorías inactivas';
      default:
        return 'No hay categorías registradas';
    }
  });

  nameError = computed((): string | null => {
    if (!this.nameTouched()) return null;
    const val = this.formName().trim();
    if (!val) return 'El nombre es obligatorio';
    if (val.length < 2) return 'Mínimo 2 caracteres';
    if (val.length > 100) return 'Máximo 100 caracteres';
    return null;
  });

  descriptionError = computed((): string | null => {
    if (!this.descriptionTouched()) return null;
    const val = this.formDescription().trim();
    if (val.length > 500) return 'Máximo 500 caracteres';
    return null;
  });

  hasClientErrors = computed(() => {
    const name = this.formName().trim();
    if (!name || name.length < 2 || name.length > 100) return true;
    if (this.formDescription().trim().length > 500) return true;
    return false;
  });

  isFormValid = computed(() => this.formName().trim().length > 0);

  private readonly baseColumns: DataTableColumn[] = [
    { key: 'name', label: 'Nombre', type: 'text', align: 'left', sortKey: 'name' },
    { key: 'description', label: 'Descripción', type: 'truncate', align: 'left', width: '26rem' },
    { key: 'isActive', label: 'Estado', type: 'badge', align: 'center' },
    { key: 'createdAt', label: 'Creado', type: 'date', sortKey: 'createdAt' },
  ];

  readonly tableColumns = computed<DataTableColumn[]>(() =>
    this.canWrite()
      ? [...this.baseColumns, { key: 'actions', label: 'Acciones', align: 'center' }]
      : [...this.baseColumns],
  );

  constructor() {
    // Effect: carga el listado desde la URL (página + estado + orden)
    effect(() => {
      const page = this.page();
      const status = this.isActiveFilter();
      const sortBy = this.sortField();
      const direction = this.sortDirection();
      untracked(() =>
        this.state.loadCategories(
          page,
          this.state.pageSize(),
          statusToIsActive(status),
          sortBy,
          direction,
        ),
      );
    });

    // Effect: conteos de los tabs (al entrar y tras crear/editar/eliminar)
    effect(() => {
      this.state.operationSuccess();
      untracked(() => this.state.loadStats());
    });
    effect(() => {
      if (this.state.operationSuccess() > 0) {
        this.modalService.close();

        const messages = {
          create: 'Categoría creada correctamente',
          edit: 'Categoría actualizada correctamente',
          delete: 'Categoría eliminada correctamente',
        };

        const action = this.pendingAction();
        if (action) {
          this.toastService.success(messages[action]);
          this.pendingAction.set(null);
        }
      }
    });

    effect(() => {
      if (!this.modalService.isOpen()) {
        this.state.clearErrors();
        this.formName.set('');
        this.formDescription.set('');
        this.editingIsActive.set(true);
        this.selectedCategory.set(null);
        this.nameTouched.set(false);
        this.descriptionTouched.set(false);
      }
    });

    effect(() => {
      if (this.state.selectedDetail()) {
        const detail = this.state.selectedDetail();
        if (detail) {
          this.formName.set(detail.name);
          this.formDescription.set(detail.description || '');
          this.editingIsActive.set(detail.isActive);
        }
      }
    });

    effect(() => {
      if (this.state.generalError()) {
        this.toastService.error(this.state.generalError() || 'Error desconocido');
      }
    });
  }

  private markAllTouched(): void {
    this.nameTouched.set(true);
    this.descriptionTouched.set(true);
  }

  openCreateModal(): void {
    this.formName.set('');
    this.formDescription.set('');
    this.modalService.open({
      title: 'Nueva Categoría',
      template: this.createModalTemplate,
      size: 'md',
      onConfirm: () => this.confirmCreateCategory(),
      isLoading: () => this.state.isSaving(),
      onCancel: () => {},
    });
  }

  confirmCreateCategory(): false | void {
    this.markAllTouched();

    if (this.hasClientErrors()) {
      return false;
    }

    this.pendingAction.set('create');
    const request: CreateCategoryRequest = {
      name: this.formName(),
      description: this.formDescription() || undefined,
    };

    this.state.createCategory(request);
  }

  openEditModal(category: CategoryDto): void {
    this.selectedCategory.set(category);
    this.state.loadCategoryById(category.id);
    this.modalService.open({
      title: 'Editar Categoría',
      template: this.editModalTemplate,
      size: 'md',
      onConfirm: () => this.confirmEditCategory(),
      isLoading: () => this.state.isSaving() || this.state.isLoadingDetail(),
      onCancel: () => {},
    });
  }

  confirmEditCategory(): false | void {
    this.markAllTouched();

    if (this.hasClientErrors() || !this.selectedCategory()) {
      return false;
    }

    this.pendingAction.set('edit');
    const request: UpdateCategoryRequest = {
      name: this.formName(),
      description: this.formDescription() || undefined,
      isActive: this.editingIsActive(),
    };

    this.state.updateCategory(this.selectedCategory()!.id, request);
  }

  openDeleteModal(category: CategoryDto): void {
    this.selectedCategory.set(category);
    this.modalService.open({
      title: 'Eliminar Categoría',
      template: this.deleteModalTemplate,
      size: 'md',
      onConfirm: () => this.confirmDeleteCategory(),
      isLoading: () => this.state.isDeleting(),
      onCancel: () => {},
    });
  }

  confirmDeleteCategory(): void {
    if (!this.selectedCategory()) return;
    this.pendingAction.set('delete');
    this.state.deleteCategory(this.selectedCategory()!.id);
  }

  onIsActiveFilterChange(value: string): void {
    const status = parseStatus(value);
    updateTableQueryParams(this.router, this.route, {
      status: status === 'all' ? null : status,
      page: null,
    });
  }

  onPageChange(page: number): void {
    updateTableQueryParams(this.router, this.route, {
      page: page <= 1 ? null : page,
    });
  }

  onSortChange(value: string): void {
    const [sortBy, direction] = value.split(':');
    updateTableQueryParams(this.router, this.route, {
      sort: sortBy === 'createdAt' ? null : sortBy,
      dir: direction,
      page: null,
    });
  }

  onHeaderSort(event: TableSortEvent): void {
    if (event.direction === null) {
      updateTableQueryParams(this.router, this.route, { sort: null, dir: null, page: null });
      return;
    }
    this.onSortChange(`${event.field}:${event.direction}`);
  }

  clearFilters(): void {
    updateTableQueryParams(this.router, this.route, { status: null, page: null });
  }

  onEditClick(category: unknown): void {
    this.openEditModal(category as CategoryDto);
  }

  onDeleteClick(category: unknown): void {
    this.openDeleteModal(category as CategoryDto);
  }

  refreshCategories(): void {
    this.state.loadCategories(
      this.page(),
      this.state.pageSize(),
      statusToIsActive(this.isActiveFilter()),
      this.sortField(),
      this.sortDirection(),
    );
  }

  getCurrentPageForDataTable(): number {
    return this.page();
  }
}

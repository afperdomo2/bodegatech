import {
  ChangeDetectionStrategy,
  Component,
  computed,
  effect,
  inject,
  signal,
  untracked,
  ViewChild,
} from '@angular/core';
import { CommonModule } from '@angular/common';
import { toSignal } from '@angular/core/rxjs-interop';
import { ActivatedRoute, Router } from '@angular/router';
import type { SupplierDto } from '../../../../../core/models/responses/supplier.responses';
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
import { ModalService } from '../../../../../shared/services/modal.service';
import { ToastService } from '../../../../../shared/services/toast.service';
import { SupplierStateService } from '../../state/supplier-state.service';
import { SupplierCreateModalComponent } from '../../components/supplier-create-modal.component';
import { SupplierEditModalComponent } from '../../components/supplier-edit-modal.component';
import { SupplierDeleteModalComponent } from '../../components/supplier-delete-modal.component';
import { AuthService } from '../../../../../core/auth/auth.service';

const SUPPLIER_SORT_FIELDS = ['createdAt', 'name', 'nit'] as const;

@Component({
  selector: 'bt-suppliers',
  standalone: true,
  imports: [
    CommonModule,
    PageHeader,
    Button,
    DataTable,
    BtCellDirective,
    SegmentedControl,
    DropdownMenu,
    SupplierCreateModalComponent,
    SupplierEditModalComponent,
    SupplierDeleteModalComponent,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './suppliers.html',
})
export class SuppliersComponent {
  protected state = inject(SupplierStateService);
  protected modalService = inject(ModalService);
  protected toastService = inject(ToastService);
  private auth = inject(AuthService);

  readonly canWrite = computed(() => this.auth.can('suppliers:write'));
  readonly canDelete = computed(() => this.auth.can('suppliers:delete'));

  private route = inject(ActivatedRoute);
  private router = inject(Router);

  @ViewChild('createModalComponent') createModalComponent?: SupplierCreateModalComponent;
  @ViewChild('editModalComponent') editModalComponent?: SupplierEditModalComponent;
  @ViewChild('deleteModalComponent') deleteModalComponent?: SupplierDeleteModalComponent;

  selectedSupplier = signal<SupplierDto | null>(null);
  pendingAction = signal<'create' | 'edit' | 'delete' | null>(null);

  private queryParams = toSignal(this.route.queryParamMap, { requireSync: true });
  readonly isActiveFilter = computed(() => parseStatus(this.queryParams().get('status')));
  readonly page = computed(() => parsePage(this.queryParams().get('page')));
  readonly sortField = computed(() =>
    parseSortField(this.queryParams().get('sort'), SUPPLIER_SORT_FIELDS, 'createdAt'),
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
    { value: 'nit:asc', label: 'NIT (A-Z)', icon: 'sort_by_alpha' },
    { value: 'nit:desc', label: 'NIT (Z-A)', icon: 'sort_by_alpha' },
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
        return 'No hay proveedores activos';
      case 'inactive':
        return 'No hay proveedores inactivos';
      default:
        return 'No hay proveedores registrados';
    }
  });

  private _editPending = signal(false);

  private readonly baseColumns: DataTableColumn[] = [
    {
      key: 'name',
      label: 'Proveedor',
      type: 'stacked',
      subtitleKey: 'nit',
      align: 'left',
      width: '13rem',
      sortKey: 'name',
    },
    {
      key: 'contactName',
      label: 'Contacto',
      type: 'stacked',
      subtitleKey: 'phone',
      align: 'left',
      width: '11rem',
    },
    { key: 'email', label: 'Email', type: 'truncate', align: 'left', width: '14rem' },
    { key: 'isActive', label: 'Estado', type: 'badge', align: 'center' },
    { key: 'createdAt', label: 'Creado', type: 'date', sortKey: 'createdAt' },
  ];

  readonly tableColumns = computed<DataTableColumn[]>(() => {
    const columns = [...this.baseColumns];
    if (this.canWrite() || this.canDelete()) {
      columns.push({ key: 'actions', label: 'Acciones', align: 'center' });
    }
    return columns;
  });

  constructor() {
    // Effect: carga el listado desde la URL (página + estado + orden)
    effect(() => {
      const page = this.page();
      const status = this.isActiveFilter();
      const sortBy = this.sortField();
      const direction = this.sortDirection();
      untracked(() =>
        this.state.loadSuppliers(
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
          create: 'Proveedor creado correctamente',
          edit: 'Proveedor actualizado correctamente',
          delete: 'Proveedor eliminado correctamente',
        };

        const action = this.pendingAction();
        if (action && action in messages) {
          this.toastService.success(messages[action as keyof typeof messages]);
          this.pendingAction.set(null);
        }
      }
    });

    effect(() => {
      if (!this.modalService.isOpen()) {
        this.state.clearErrors();
        this.selectedSupplier.set(null);
      }
    });

    effect(() => {
      if (this.state.generalError()) {
        this.toastService.error(this.state.generalError() || 'Error desconocido');
      }
    });

    effect(() => {
      const detail = this.state.selectedDetail();
      const isLoading = this.state.isLoadingDetail();
      if (this._editPending() && detail && !isLoading) {
        this._editPending.set(false);
        if (!this.editModalComponent) return;

        this.editModalComponent.reset();
        this.editModalComponent.loadSupplierData(detail);

        this.modalService.open({
          title: `Editar: ${detail.name}`,
          template: this.editModalComponent.templateRef,
          size: 'lg',
          onConfirm: () => this.confirmEditSupplier(detail.id),
          isLoading: () => this.state.isSaving() || this.state.isLoadingDetail(),
          onCancel: () => {},
        });
      }
    });
  }

  // ========== CREATE ==========

  openCreateModal(): void {
    if (!this.createModalComponent) return;
    this.state.clearErrors();
    this.createModalComponent.reset();

    this.modalService.open({
      title: 'Crear Proveedor',
      template: this.createModalComponent.templateRef,
      size: 'lg',
      onConfirm: () => this.confirmCreateSupplier(),
      isLoading: () => this.state.isSaving(),
      onCancel: () => {},
    });
  }

  confirmCreateSupplier(): false | void {
    if (!this.createModalComponent) return;
    const formRequest = this.createModalComponent.triggerSubmit();
    if (!formRequest) return false;
    this.pendingAction.set('create');
    this.state.createSupplier(formRequest);
  }

  // ========== EDIT ==========

  openEditModal(supplier: SupplierDto): void {
    this.selectedSupplier.set(supplier);
    this._editPending.set(true);
    this.state.loadSupplierById(supplier.id);
  }

  confirmEditSupplier(supplierId: string): false | void {
    if (!this.editModalComponent) return;
    const formRequest = this.editModalComponent.triggerSubmit();
    if (!formRequest) return false;
    this.pendingAction.set('edit');
    this.state.updateSupplier(supplierId, formRequest);
  }

  // ========== DELETE ==========

  openDeleteModal(supplier: SupplierDto): void {
    this.selectedSupplier.set(supplier);

    if (!this.deleteModalComponent) return;

    this.modalService.open({
      title: 'Eliminar Proveedor',
      template: this.deleteModalComponent.templateRef,
      size: 'md',
      onConfirm: () => this.confirmDeleteSupplier(),
      isLoading: () => this.state.isDeleting(),
      onCancel: () => {},
    });
  }

  confirmDeleteSupplier(): void {
    if (!this.selectedSupplier()) return;
    this.pendingAction.set('delete');
    this.state.deleteSupplier(this.selectedSupplier()!.id);
  }

  // ========== FILTER & PAGINATION ==========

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

  refreshSuppliers(): void {
    this.state.loadSuppliers(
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

  onEditClick(supplier: unknown): void {
    this.openEditModal(supplier as SupplierDto);
  }

  onDeleteClick(supplier: unknown): void {
    this.openDeleteModal(supplier as SupplierDto);
  }
}

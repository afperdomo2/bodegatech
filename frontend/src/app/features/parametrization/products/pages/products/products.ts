import { CommonModule } from '@angular/common';
import type { OnDestroy } from '@angular/core';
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
import { toSignal } from '@angular/core/rxjs-interop';
import { ActivatedRoute, Router } from '@angular/router';
import { Subject } from 'rxjs';
import type { ProductSummaryDto } from '../../../../../core/models/responses/product.responses';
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
import { SearchInput } from '../../../../../shared/components/search-input/search-input';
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
import { ProductStateService } from '../../state/product-state.service';
import { ProductCreateModalComponent } from '../../components/product-create-modal.component';
import { ProductEditModalComponent } from '../../components/product-edit-modal.component';
import { ProductDeleteModalComponent } from '../../components/product-delete-modal.component';
import { ProductImagesModalComponent } from '../../components/product-images-modal.component';
import { AuthService } from '../../../../../core/auth/auth.service';

const PRODUCT_SORT_FIELDS = ['createdAt', 'name', 'salePrice'] as const;

@Component({
  selector: 'bt-products',
  standalone: true,
  imports: [
    CommonModule,
    PageHeader,
    Button,
    DataTable,
    BtCellDirective,
    SegmentedControl,
    DropdownMenu,
    SearchInput,
    ProductCreateModalComponent,
    ProductEditModalComponent,
    ProductDeleteModalComponent,
    ProductImagesModalComponent,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './products.html',
  styleUrl: './products.scss',
})
export class ProductsComponent implements OnDestroy {
  protected state = inject(ProductStateService);
  protected modalService = inject(ModalService);
  protected toastService = inject(ToastService);
  private auth = inject(AuthService);

  readonly canWrite = computed(() => this.auth.can('products:write'));
  readonly canDelete = computed(() => this.auth.can('products:delete'));

  private route = inject(ActivatedRoute);
  private router = inject(Router);

  private destroy$ = new Subject<void>();

  // ViewChild para los 3 componentes modales
  @ViewChild('createModalComponent') createModalComponent?: ProductCreateModalComponent;
  @ViewChild('editModalComponent') editModalComponent?: ProductEditModalComponent;
  @ViewChild('deleteModalComponent') deleteModalComponent?: ProductDeleteModalComponent;
  @ViewChild('imagesModalComponent') imagesModalComponent?: ProductImagesModalComponent;

  selectedProduct = signal<ProductSummaryDto | null>(null);
  pendingAction = signal<'create' | 'edit' | 'delete' | null>(null);

  private queryParams = toSignal(this.route.queryParamMap, { requireSync: true });
  readonly isActiveFilter = computed(() => parseStatus(this.queryParams().get('status')));
  readonly page = computed(() => parsePage(this.queryParams().get('page')));
  readonly search = computed(() => this.queryParams().get('q')?.trim() ?? '');
  readonly sortField = computed(() =>
    parseSortField(this.queryParams().get('sort'), PRODUCT_SORT_FIELDS, 'createdAt'),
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
    { value: 'salePrice:asc', label: 'Precio (menor → mayor)', icon: 'arrow_upward' },
    { value: 'salePrice:desc', label: 'Precio (mayor → menor)', icon: 'arrow_downward' },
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
        return 'No hay productos activos';
      case 'inactive':
        return 'No hay productos inactivos';
      default:
        return 'No hay productos registrados';
    }
  });

  // Control para el effect de edit modal
  private _editPending = signal(false);

  private readonly baseColumns: DataTableColumn[] = [
    {
      key: 'name',
      label: 'Producto',
      type: 'stacked',
      subtitleKey: 'sku',
      subtitleFormatter: (value: unknown) => `SKU: ${value}`,
      imageKey: 'mainImageUrl',
      imageAlt: 'producto',
      align: 'left',
      width: '18rem',
      sortKey: 'name',
    },
    {
      key: 'salePrice',
      label: 'Precio de Venta',
      type: 'number',
      align: 'right',
      sortKey: 'salePrice',
    },
    { key: 'unitName', label: 'Unidad', type: 'text', align: 'center' },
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
      const search = this.search();
      untracked(() =>
        this.state.loadProducts(
          page,
          this.state.pageSize(),
          statusToIsActive(status),
          sortBy,
          direction,
          search,
        ),
      );
    });

    // Effect: conteos de los tabs (al entrar y tras crear/editar/eliminar)
    effect(() => {
      this.state.operationSuccess();
      untracked(() => this.state.loadStats());
    });

    // Effect: operación exitosa (create, edit, delete)
    effect(() => {
      if (this.state.operationSuccess() > 0) {
        this.modalService.close();

        const messages = {
          create: 'Producto creado correctamente',
          edit: 'Producto actualizado correctamente',
          delete: 'Producto eliminado correctamente',
        };

        const action = this.pendingAction();
        if (action && action in messages) {
          this.toastService.success(messages[action as keyof typeof messages]);
          this.pendingAction.set(null);
        }
      }
    });

    // Effect: cerrar modal y limpiar errores
    effect(() => {
      if (!this.modalService.isOpen()) {
        this.state.clearErrors();
        this.selectedProduct.set(null);
      }
    });

    // Effect: mostrar errores generales
    effect(() => {
      if (this.state.generalError()) {
        this.toastService.error(this.state.generalError() || 'Error desconocido');
      }
    });

    // Effect: abre el modal de edición cuando el detalle llega
    effect(() => {
      const detail = this.state.selectedDetail();
      const isLoading = this.state.isLoadingDetail();
      if (this._editPending() && detail && !isLoading) {
        this._editPending.set(false);
        if (!this.editModalComponent) return;

        // Reiniciar estado del modal antes de cargar nuevos datos
        this.editModalComponent.reset();

        // Cargar datos en el formulario
        this.editModalComponent.loadProductData(detail);

        this.modalService.open({
          title: `Editar: ${detail.name}`,
          template: this.editModalComponent.editModalTemplate,
          size: 'xl',
          onConfirm: () => this.confirmEditProduct(detail.id),
          isLoading: () => this.state.isSaving() || this.state.isLoadingDetail(),
          onCancel: () => {},
        });
      }
    });
  }

  ngOnDestroy(): void {
    this.destroy$.next();
    this.destroy$.complete();
  }

  // ========== CREATE ==========

  openCreateModal(): void {
    // Cargar dependencias (categorías, unidades) de forma lazy
    this.state.loadFormDependencies();

    if (!this.createModalComponent) return;
    this.createModalComponent.reset();

    this.modalService.open({
      title: 'Crear Producto',
      template: this.createModalComponent.createModalTemplate,
      size: 'xl',
      onConfirm: () => this.confirmCreateProduct(),
      isLoading: () => this.state.isSaving(),
      onCancel: () => {},
    });
  }

  confirmCreateProduct(): false | void {
    if (!this.createModalComponent) return;

    const formRequest = this.createModalComponent.triggerSubmit();
    if (!formRequest) return false;

    this.pendingAction.set('create');
    this.state.createProduct(formRequest);
  }

  // ========== EDIT ==========

  openEditModal(product: ProductSummaryDto): void {
    this.selectedProduct.set(product);
    this._editPending.set(true); // Activar el effect que espera el detalle
    this.state.loadFormDependencies();
    this.state.loadProductById(product.id);
  }

  confirmEditProduct(productId: string): false | void {
    if (!this.editModalComponent) return;

    const formRequest = this.editModalComponent.triggerSubmit();
    if (!formRequest) return false;

    this.pendingAction.set('edit');
    this.state.updateProduct(productId, formRequest);
  }

  // ========== DELETE ==========

  openDeleteModal(product: ProductSummaryDto): void {
    this.selectedProduct.set(product);

    if (!this.deleteModalComponent) return;

    this.modalService.open({
      title: 'Eliminar Producto',
      template: this.deleteModalComponent.deleteModalTemplate,
      size: 'md',
      onConfirm: () => this.confirmDeleteProduct(),
      isLoading: () => this.state.isDeleting(),
      onCancel: () => {},
    });
  }

  confirmDeleteProduct(): void {
    if (!this.selectedProduct()) return;
    this.pendingAction.set('delete');
    this.state.deleteProduct(this.selectedProduct()!.id);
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
    updateTableQueryParams(this.router, this.route, {
      status: null,
      page: null,
    });
  }

  /** Limpia estado y búsqueda; lo usa el estado vacío para volver al listado completo. */
  clearAllFilters(): void {
    updateTableQueryParams(this.router, this.route, {
      status: null,
      q: null,
      page: null,
    });
  }

  onSearch(value: string): void {
    updateTableQueryParams(this.router, this.route, {
      q: value.trim() || null,
      page: null,
    });
  }

  // ========== TABLE ACTIONS ==========

  onEditClick(product: unknown): void {
    this.openEditModal(product as ProductSummaryDto);
  }

  onDeleteClick(product: unknown): void {
    this.openDeleteModal(product as ProductSummaryDto);
  }

  onImagesClick(product: unknown): void {
    this.openImagesModal(product as ProductSummaryDto);
  }

  // ========== IMAGES MODAL ==========

  openImagesModal(product: ProductSummaryDto): void {
    this.selectedProduct.set(product);

    if (!this.imagesModalComponent) return;

    // Resetear el formulario (limpiar lista de imágenes)
    this.imagesModalComponent.resetForm();

    // Cargar imágenes existentes desde el backend
    this.imagesModalComponent.loadExistingImages(product.id);

    this.modalService.open({
      title: `Imágenes: ${product.name}`,
      template: this.imagesModalComponent.imagesModalTemplate,
      size: 'xl',
      hideFooter: true,
      onCancel: () => {},
    });
  }

  refreshProducts(): void {
    this.state.loadProducts(
      this.page(),
      this.state.pageSize(),
      statusToIsActive(this.isActiveFilter()),
      this.sortField(),
      this.sortDirection(),
      this.search(),
    );
  }

  getCurrentPageForDataTable(): number {
    return this.page();
  }
}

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
import type { OnInit } from '@angular/core';
import type { InventorySummaryDto } from '../../../../../core/models/responses/inventory.responses';
import type { WarehouseDto } from '../../../../../core/models/responses/warehouse.responses';
import {
  parseBooleanParam,
  parsePage,
  parseSortDirection,
  parseSortField,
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
import { InventoryStateService } from '../../state/inventory-state.service';
import { InventoryDetailModalComponent } from '../../components/inventory-detail-modal.component';
import { WarehouseService } from '../../../../../core/services/warehouse.service';
import { ImageThumbnail } from '../../../../../shared/components/image-thumbnail/image-thumbnail';

const INVENTORY_SORT_FIELDS = ['createdAt', 'quantity'] as const;

@Component({
  selector: 'bt-inventory',
  standalone: true,
  imports: [
    CommonModule,
    PageHeader,
    Button,
    DataTable,
    BtCellDirective,
    SegmentedControl,
    DropdownMenu,
    InventoryDetailModalComponent,
    ImageThumbnail,
    SearchInput,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './inventory.html',
  styleUrl: './inventory.scss',
})
export class InventoryComponent implements OnInit {
  protected state = inject(InventoryStateService);
  protected modalService = inject(ModalService);
  protected toastService = inject(ToastService);
  private warehouseService = inject(WarehouseService);
  private route = inject(ActivatedRoute);
  private router = inject(Router);

  @ViewChild('detailModalComponent') detailModalComponent?: InventoryDetailModalComponent;

  warehouses = signal<WarehouseDto[]>([]);

  private queryParams = toSignal(this.route.queryParamMap, { requireSync: true });
  readonly selectedWarehouseId = computed(() => this.queryParams().get('warehouse') ?? '');
  readonly lowStockFilter = computed(() => parseBooleanParam(this.queryParams().get('lowStock')));
  readonly page = computed(() => parsePage(this.queryParams().get('page')));
  readonly search = computed(() => this.queryParams().get('q')?.trim() ?? '');
  readonly sortField = computed(() =>
    parseSortField(this.queryParams().get('sort'), INVENTORY_SORT_FIELDS, 'createdAt'),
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
    { value: 'quantity:asc', label: 'Disponible (menor → mayor)', icon: 'arrow_upward' },
    { value: 'quantity:desc', label: 'Disponible (mayor → menor)', icon: 'arrow_downward' },
  ];

  readonly sortLabel = computed(
    () => this.sortItems.find((item) => item.value === this.sortValue())?.label ?? 'Ordenar',
  );

  readonly stockSelection = computed(() => (this.lowStockFilter() ? 'low' : 'all'));

  readonly stockOptions = computed<SegmentedOption[]>(() => {
    const stats = this.state.stats();
    return [
      { value: 'all', label: 'Todos', icon: 'apps', count: stats?.total },
      { value: 'low', label: 'Stock bajo', icon: 'warning', count: stats?.lowStock },
    ];
  });

  readonly selectedWarehouseName = computed(
    () => this.warehouses().find((w) => w.id === this.selectedWarehouseId())?.name ?? '',
  );

  tableColumns: DataTableColumn[] = [
    { key: 'productName', label: 'Producto', align: 'left' },
    { key: 'warehouseName', label: 'Bodega', align: 'left' },
    { key: 'stock', label: 'Disponible', align: 'right', sortKey: 'quantity' },
    { key: 'isLowStock', label: 'Stock', type: 'badge', align: 'center' },
    { key: 'actions', label: 'Acciones', align: 'center' },
  ];

  constructor() {
    // Effect: carga el listado desde la URL (página + filtros + orden)
    effect(() => {
      const page = this.page();
      const warehouseId = this.selectedWarehouseId();
      const lowStock = this.lowStockFilter();
      const sortBy = this.sortField();
      const direction = this.sortDirection();
      const search = this.search();
      untracked(() =>
        this.state.loadInventories(
          page,
          this.state.pageSize(),
          warehouseId || undefined,
          lowStock || undefined,
          sortBy,
          direction,
          search,
        ),
      );
    });

    // Effect: conteos de los tabs (al entrar y al cambiar de bodega)
    effect(() => {
      const warehouseId = this.selectedWarehouseId();
      untracked(() => this.state.loadStats(warehouseId || undefined));
    });

    effect(() => {
      const error = this.state.generalError();
      if (error) {
        this.toastService.error(error);
      }
    });

    effect(() => {
      if (!this.modalService.isOpen()) {
        this.state.clearErrors();
      }
    });

    effect(() => {
      const detail = this.state.selectedDetail();
      const isLoading = this.state.isLoadingDetail();
      if (detail && !isLoading) {
        this.openDetailModal();
      }
    });
  }

  ngOnInit(): void {
    this.warehouseService.getAll(1, 200).subscribe({
      next: (response) => this.warehouses.set(response.data.items),
    });
  }

  onWarehouseFilterChange(warehouseId: string): void {
    updateTableQueryParams(this.router, this.route, {
      warehouse: warehouseId || null,
      page: null,
    });
  }

  onStockFilterChange(value: string): void {
    updateTableQueryParams(this.router, this.route, {
      lowStock: value === 'low' ? 'true' : null,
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

  clearWarehouse(): void {
    updateTableQueryParams(this.router, this.route, { warehouse: null, page: null });
  }

  clearLowStock(): void {
    updateTableQueryParams(this.router, this.route, { lowStock: null, page: null });
  }

  clearFilters(): void {
    updateTableQueryParams(this.router, this.route, {
      warehouse: null,
      lowStock: null,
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

  onRefresh(): void {
    this.state.loadInventories(
      this.page(),
      this.state.pageSize(),
      this.selectedWarehouseId() || undefined,
      this.lowStockFilter() || undefined,
      this.sortField(),
      this.sortDirection(),
      this.search(),
    );
  }

  openDetailModal(): void {
    if (!this.detailModalComponent) return;
    this.modalService.open({
      title: 'Detalle de Inventario',
      template: this.detailModalComponent.templateRef,
      size: '3xl',
      hideFooter: true,
    });
  }

  onRowDetailClick(item: InventorySummaryDto): void {
    this.state.loadInventoryById(item.id);
  }

  getCurrentPageForDataTable(): number {
    return this.page();
  }

  formatAvailableQuantity(item: InventorySummaryDto): string {
    return item?.availableQuantity?.toLocaleString('es-CO') ?? '—';
  }

  formatReservedQuantity(item: InventorySummaryDto): string {
    return item?.reservedQuantity?.toLocaleString('es-CO') ?? '—';
  }
}

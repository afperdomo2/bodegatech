import {
  ChangeDetectionStrategy,
  Component,
  computed,
  effect,
  inject,
  untracked,
  ViewChild,
} from '@angular/core';
import { CommonModule } from '@angular/common';
import { toSignal } from '@angular/core/rxjs-interop';
import { ActivatedRoute, Router } from '@angular/router';
import type { InventoryMovementSummaryDto } from '../../../../../core/models/responses/movement.responses';
import {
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
  DropdownMenu,
  type DropdownMenuItem,
} from '../../../../../shared/components/dropdown-menu/dropdown-menu';
import { MovementTypeBadge } from '../../../../../shared/components/movement-type-badge/movement-type-badge';
import { ModalService } from '../../../../../shared/services/modal.service';
import { ToastService } from '../../../../../shared/services/toast.service';
import { MovementStateService } from '../../state/movement-state.service';
import { MovementDetailModalComponent } from '../../components/movement-detail-modal.component';
import {
  formatFullDate as formatFullDateValue,
  formatRelativeDateTime as formatRelativeDateTimeValue,
} from '../../../../../core/utils/date.utils';

const MOVEMENT_SORT_FIELDS = ['createdAt'] as const;

@Component({
  selector: 'bt-movements',
  standalone: true,
  imports: [
    CommonModule,
    PageHeader,
    Button,
    DataTable,
    BtCellDirective,
    DropdownMenu,
    SearchInput,
    MovementTypeBadge,
    MovementDetailModalComponent,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './movements.html',
  styleUrl: './movements.scss',
})
export class MovementsComponent {
  protected state = inject(MovementStateService);
  protected modalService = inject(ModalService);
  protected toastService = inject(ToastService);

  private route = inject(ActivatedRoute);
  private router = inject(Router);

  @ViewChild('detailModalComponent') detailModalComponent?: MovementDetailModalComponent;

  private queryParams = toSignal(this.route.queryParamMap, { requireSync: true });
  readonly page = computed(() => parsePage(this.queryParams().get('page')));
  readonly search = computed(() => this.queryParams().get('q')?.trim() ?? '');
  readonly sortField = computed(() =>
    parseSortField(this.queryParams().get('sort'), MOVEMENT_SORT_FIELDS, 'createdAt'),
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
  ];

  readonly sortLabel = computed(
    () => this.sortItems.find((item) => item.value === this.sortValue())?.label ?? 'Ordenar',
  );

  tableColumns: DataTableColumn[] = [
    { key: 'type', label: 'Tipo', align: 'left', sortKey: 'type' },
    { key: 'warehouseName', label: 'Bodega', align: 'left' },
    { key: 'detailCount', label: 'Productos', align: 'center' },
    { key: 'createdAt', label: 'Fecha', type: 'date', sortKey: 'createdAt' },
    { key: 'actions', label: '', align: 'center' },
  ];

  constructor() {
    // Effect: carga el listado desde la URL (página + orden)
    effect(() => {
      const page = this.page();
      const sortBy = this.sortField();
      const direction = this.sortDirection();
      const search = this.search();
      untracked(() =>
        this.state.loadMovements(page, this.state.pageSize(), sortBy, direction, search),
      );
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

  onSearch(value: string): void {
    updateTableQueryParams(this.router, this.route, {
      q: value.trim() || null,
      page: null,
    });
  }

  onRefresh(): void {
    this.state.loadMovements(
      this.page(),
      this.state.pageSize(),
      this.sortField(),
      this.sortDirection(),
      this.search(),
    );
  }

  onRowDetailClick(item: InventoryMovementSummaryDto): void {
    this.state.loadMovementById(item.id);
  }

  openDetailModal(): void {
    if (!this.detailModalComponent) return;
    this.modalService.open({
      title: 'Detalle de Movimiento',
      template: this.detailModalComponent.templateRef,
      size: '4xl',
      hideFooter: true,
    });
  }

  getCurrentPageForDataTable(): number {
    return this.page();
  }

  formatFullDate(dateStr: string): string {
    return formatFullDateValue(dateStr);
  }

  formatRelativeDateTime(dateStr: string): string {
    return formatRelativeDateTimeValue(dateStr);
  }
}

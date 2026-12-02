import { CommonModule } from '@angular/common';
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
import type { MeasurementUnitDto } from '../../../../../core/models/responses/unit.responses';
import { getUnitTypeLabel, type UnitType } from '../../../../../core/constants/unit-type.constants';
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
import { UnitStateService } from '../../state/unit-state.service';
import { UnitCreateModalComponent } from '../../components/unit-create-modal.component';
import { UnitEditModalComponent } from '../../components/unit-edit-modal.component';
import { UnitDeleteModalComponent } from '../../components/unit-delete-modal.component';
import { AuthService } from '../../../../../core/auth/auth.service';

const UNIT_SORT_FIELDS = ['createdAt', 'name', 'abbreviation'] as const;

@Component({
  selector: 'bt-units',
  standalone: true,
  imports: [
    CommonModule,
    PageHeader,
    Button,
    DataTable,
    BtCellDirective,
    SegmentedControl,
    DropdownMenu,
    UnitCreateModalComponent,
    UnitEditModalComponent,
    UnitDeleteModalComponent,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './units.html',
  styleUrl: './units.scss',
})
export class UnitsComponent {
  protected state = inject(UnitStateService);
  protected modalService = inject(ModalService);
  protected toastService = inject(ToastService);
  private auth = inject(AuthService);

  readonly canWrite = computed(() => this.auth.can('units:write'));

  private route = inject(ActivatedRoute);
  private router = inject(Router);

  @ViewChild(UnitCreateModalComponent) createModalComponent!: UnitCreateModalComponent;
  @ViewChild(UnitEditModalComponent) editModalComponent!: UnitEditModalComponent;
  @ViewChild(UnitDeleteModalComponent) deleteModalComponent!: UnitDeleteModalComponent;

  protected getUnitTypeLabel = getUnitTypeLabel;

  formName = signal('');
  formAbbreviation = signal('');
  formType = signal<UnitType | null>(null);
  formIsBaseUnit = signal(true);
  formBaseUnitId = signal<string | null>(null);
  formConversionFactor = signal('');

  selectedUnit = signal<MeasurementUnitDto | null>(null);
  pendingAction = signal<'create' | 'edit' | 'delete' | null>(null);

  private queryParams = toSignal(this.route.queryParamMap, { requireSync: true });
  readonly isActiveFilter = computed(() => parseStatus(this.queryParams().get('status')));
  readonly page = computed(() => parsePage(this.queryParams().get('page')));
  readonly sortField = computed(() =>
    parseSortField(this.queryParams().get('sort'), UNIT_SORT_FIELDS, 'createdAt'),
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
    { value: 'abbreviation:asc', label: 'Abreviación (A-Z)', icon: 'sort_by_alpha' },
    { value: 'abbreviation:desc', label: 'Abreviación (Z-A)', icon: 'sort_by_alpha' },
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
        return 'No hay unidades activas';
      case 'inactive':
        return 'No hay unidades inactivas';
      default:
        return 'No hay unidades de medida registradas';
    }
  });

  private readonly baseColumns: DataTableColumn[] = [
    { key: 'isBaseUnit', label: 'Base', type: 'checkbox-disabled', align: 'center' },
    { key: 'name', label: 'Nombre', type: 'text', align: 'left', sortKey: 'name' },
    {
      key: 'abbreviation',
      label: 'Abreviación',
      type: 'text',
      align: 'center',
      sortKey: 'abbreviation',
    },
    {
      key: 'type',
      label: 'Tipo',
      type: 'text',
      align: 'center',
      sortKey: 'type',
      formatter: (value: unknown) => getUnitTypeLabel(value as UnitType),
    },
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
        this.state.loadUnits(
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
          create: 'Unidad de medida creada correctamente',
          edit: 'Unidad de medida actualizada correctamente',
          delete: 'Unidad de medida eliminada correctamente',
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
        this.resetFormSignals();
        this.selectedUnit.set(null);
      }
    });

    effect(() => {
      if (this.state.selectedDetail()) {
        const detail = this.state.selectedDetail();
        if (detail) {
          this.formName.set(detail.name);
          this.formAbbreviation.set(detail.abbreviation);
          this.formType.set(detail.type);
          this.formIsBaseUnit.set(detail.isBaseUnit);
          this.formBaseUnitId.set(detail.baseUnitId);
          this.formConversionFactor.set(
            detail.conversionFactor ? detail.conversionFactor.toString() : '',
          );
        }
      }
    });

    effect(() => {
      if (this.state.generalError()) {
        this.toastService.error(this.state.generalError() || 'Error desconocido');
      }
    });
  }

  private resetFormSignals(): void {
    this.formName.set('');
    this.formAbbreviation.set('');
    this.formType.set(null);
    this.formIsBaseUnit.set(true);
    this.formBaseUnitId.set(null);
    this.formConversionFactor.set('');
  }

  onTypeChange(type: UnitType | null): void {
    this.formType.set(type);
    if (type && !this.formIsBaseUnit()) {
      this.state.loadBaseUnitsOfType(type);
      this.formBaseUnitId.set(null);
    }
  }

  onIsBaseUnitChange(isBase: boolean): void {
    this.formIsBaseUnit.set(isBase);
    if (isBase) {
      this.formBaseUnitId.set(null);
      this.formConversionFactor.set('');
    } else if (this.formType()) {
      this.state.loadBaseUnitsOfType(this.formType()!);
    }
  }

  openCreateModal(): void {
    this.resetFormSignals();
    this.state.clearErrors();
    this.createModalComponent.reset();
    this.modalService.open({
      title: 'Nueva Unidad de Medida',
      template: this.createModalComponent.templateRef,
      size: 'lg',
      onConfirm: () => this.confirmCreateUnit(),
      isLoading: () => this.state.isSaving(),
      onCancel: () => {},
    });
  }

  confirmCreateUnit(): false | void {
    const formRequest = this.createModalComponent.triggerSubmit();
    if (!formRequest) return false;
    this.pendingAction.set('create');
    this.state.createUnit(formRequest);
  }

  openEditModal(unit: MeasurementUnitDto): void {
    this.selectedUnit.set(unit);
    this.state.loadUnitById(unit.id);
    this.state.clearErrors();
    this.editModalComponent.reset();

    // Si es unidad base, cargar sus unidades derivadas
    if (unit.isBaseUnit) {
      this.state.loadRelatedUnits(unit.id);
    }

    this.modalService.open({
      title: 'Editar Unidad de Medida',
      template: this.editModalComponent.templateRef,
      size: unit.isBaseUnit ? 'xl' : 'lg',
      onConfirm: () => this.confirmEditUnit(),
      isLoading: () => this.state.isSaving() || this.state.isLoadingDetail(),
      onCancel: () => {},
    });
  }

  confirmEditUnit(): false | void {
    const formRequest = this.editModalComponent.triggerSubmit();
    if (!formRequest || !this.selectedUnit()) return false;
    this.pendingAction.set('edit');
    this.state.updateUnit(this.selectedUnit()!.id, formRequest);
  }

  openDeleteModal(unit: MeasurementUnitDto): void {
    this.selectedUnit.set(unit);
    this.modalService.open({
      title: 'Eliminar Unidad de Medida',
      template: this.deleteModalComponent.templateRef,
      size: 'md',
      onConfirm: () => this.confirmDeleteUnit(),
      isLoading: () => this.state.isDeleting(),
      onCancel: () => {},
    });
  }

  confirmDeleteUnit(): void {
    if (!this.selectedUnit()) return;
    this.pendingAction.set('delete');
    this.state.deleteUnit(this.selectedUnit()!.id);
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

  onEditClick(unit: unknown): void {
    this.openEditModal(unit as MeasurementUnitDto);
  }

  onDeleteClick(unit: unknown): void {
    this.openDeleteModal(unit as MeasurementUnitDto);
  }

  refreshUnits(): void {
    this.state.loadUnits(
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

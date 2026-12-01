import type { QueryList, TemplateRef } from '@angular/core';
import { Component, ContentChildren, computed, input, output } from '@angular/core';
import { CommonModule } from '@angular/common';
import { BtCellDirective } from './data-table-cell.directive';
import { Skeleton } from '../skeleton/skeleton';
import { ImageThumbnail } from '../image-thumbnail/image-thumbnail';
import {
  formatFullDate as formatFullDateValue,
  formatRelativeDate as formatRelativeDateValue,
} from '../../../core/utils/date.utils';
import type { SortDirection } from '../../../core/utils/query-params.utils';

/** Evento emitido al ordenar desde el encabezado de una columna. */
export interface TableSortEvent {
  field: string;
  /** `null` indica quitar el orden y volver al orden por defecto. */
  direction: SortDirection | null;
}

export interface DataTableColumn {
  key: string;
  label: string;
  width?: string;
  align?: 'left' | 'center' | 'right';
  type?:
    | 'text'
    | 'number'
    | 'status'
    | 'badge'
    | 'date'
    | 'actions'
    | 'name-with-badge'
    | 'checkbox-disabled'
    | 'stacked'
    | 'truncate';
  formatter?: (value: unknown) => string;
  badgeKey?: string;
  badgeLabel?: string;
  /** Segunda línea de una celda `stacked` (ej: NIT debajo del nombre). */
  subtitleKey?: string;
  subtitleFormatter?: (value: unknown) => string;
  /** Imagen opcional para una celda `stacked` (ej: thumbnail del producto). */
  imageKey?: string;
  imageAlt?: string;
  /** Campo de la API por el que ordena esta columna. Si se define, el header es clicable. */
  sortKey?: string;
}

@Component({
  selector: 'bt-data-table',
  standalone: true,
  imports: [CommonModule, Skeleton, ImageThumbnail],
  templateUrl: './data-table.html',
  styleUrl: './data-table.scss',
})
export class DataTable {
  @ContentChildren(BtCellDirective) cellTemplates!: QueryList<BtCellDirective>;

  columns = input<DataTableColumn[]>([]);
  data = input<unknown[]>([]);
  currentPage = input<number>(1);
  pageSize = input<number>(10);
  totalItems = input<number>(0);
  loading = input<boolean>(false);
  /** Filas placeholder mostradas mientras `loading` es true. */
  skeletonRows = input<number>(5);
  /** Muestra la acción "Imágenes" en la columna de acciones. */
  showImagesAction = input<boolean>(true);
  /** Campo activo de ordenamiento (debe coincidir con el `sortKey` de una columna). */
  sortField = input<string>('');
  /** Dirección activa de ordenamiento. */
  sortDirection = input<SortDirection>('desc');

  pageChange = output<number>();
  editClick = output<unknown>();
  deleteClick = output<unknown>();
  imagesClick = output<unknown>();
  sortChange = output<TableSortEvent>();

  get paginatedData() {
    // Server-side pagination: data() already contains only the current page
    return this.data();
  }

  get totalPagesValue() {
    return Math.ceil(this.totalItems() / this.pageSize());
  }

  get pageArray() {
    return Array.from({ length: this.totalPagesValue }, (_, i) => i + 1);
  }

  protected readonly skeletonRowsList = computed(() =>
    Array.from({ length: Math.max(1, this.skeletonRows()) }, (_, index) => index),
  );

  /** Ancho del placeholder según el tipo de columna: la silueta imita la tabla real. */
  skeletonWidth(column: DataTableColumn): string {
    switch (column.type) {
      case 'number':
        return '50%';
      case 'date':
        return '70%';
      case 'actions':
      case 'checkbox-disabled':
        return '40%';
      default:
        return '80%';
    }
  }

  previousPage(): void {
    if (this.currentPage() > 1) {
      this.pageChange.emit(this.currentPage() - 1);
    }
  }

  nextPage(): void {
    if (this.currentPage() < this.totalPagesValue) {
      this.pageChange.emit(this.currentPage() + 1);
    }
  }

  goToPage(page: number): void {
    if (page >= 1 && page <= this.totalPagesValue) {
      this.pageChange.emit(page);
    }
  }

  onEdit(item: unknown): void {
    this.editClick.emit(item);
  }

  onDelete(item: unknown): void {
    this.deleteClick.emit(item);
  }

  onImages(item: unknown): void {
    this.imagesClick.emit(item);
  }

  // eslint-disable-next-line @typescript-eslint/no-explicit-any
  getValue(item: unknown, key: string): any {
    return key
      .split('.')
      .reduce((obj: unknown, k: string) => (obj as Record<string, unknown>)?.[k], item);
  }

  getAlignClass(align?: string) {
    switch (align) {
      case 'center':
        return 'text-center';
      case 'right':
        return 'text-right';
      default:
        return 'text-left';
    }
  }

  /** Las columnas de fecha siempre se centran (encabezado y celdas). */
  getColumnAlign(column: DataTableColumn): string {
    return this.getAlignClass(column.type === 'date' ? 'center' : column.align);
  }

  /** Indica si la columna es la que ordena actualmente. */
  isSorted(column: DataTableColumn): boolean {
    return !!column.sortKey && column.sortKey === this.sortField();
  }

  /** Valor de `aria-sort` para el encabezado. */
  getAriaSort(column: DataTableColumn): 'ascending' | 'descending' | 'none' {
    if (!this.isSorted(column)) {
      return 'none';
    }
    return this.sortDirection() === 'asc' ? 'ascending' : 'descending';
  }

  /** Icono del encabezado: indica si se puede ordenar o la dirección activa. */
  getSortIcon(column: DataTableColumn): string {
    if (!this.isSorted(column)) {
      return 'unfold_more';
    }
    return this.sortDirection() === 'asc' ? 'arrow_upward' : 'arrow_downward';
  }

  /** Alterna el orden de la columna: asc -> desc -> sin orden. */
  onSort(column: DataTableColumn): void {
    if (!column.sortKey) {
      return;
    }

    let direction: SortDirection | null;
    if (this.isSorted(column)) {
      direction = this.sortDirection() === 'asc' ? 'desc' : null;
    } else {
      direction = column.type === 'number' ? 'desc' : 'asc';
    }

    this.sortChange.emit({ field: column.sortKey, direction });
  }

  getBadgeClass(value: boolean): string {
    return value ? 'bg-success/10 text-success' : 'bg-warning/10 text-warning';
  }

  getBadgeLabel(value: boolean): string {
    return value ? 'Activo' : 'Inactivo';
  }

  formatFullDate(dateString: string): string {
    return formatFullDateValue(dateString);
  }

  formatRelativeDate(dateString: string): string {
    return formatRelativeDateValue(dateString);
  }

  minValue(a: number, b: number) {
    return Math.min(a, b);
  }

  getCellTemplate(key: string): TemplateRef<unknown> | null {
    const directive = this.cellTemplates?.find((d) => d.btCell() === key);
    return directive?.templateRef ?? null;
  }
}

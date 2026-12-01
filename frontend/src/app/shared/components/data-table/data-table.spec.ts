import { Component, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { By } from '@angular/platform-browser';
import { DataTable } from './data-table';
import type { DataTableColumn, TableSortEvent } from './data-table';
import { BtCellDirective } from './data-table-cell.directive';
import { Skeleton } from '../skeleton/skeleton';
import { formatFullDate, formatRelativeDate } from '../../../core/utils/date.utils';

type Row = Record<string, unknown>;

@Component({
  standalone: true,
  imports: [DataTable, BtCellDirective],
  template: `
    <bt-data-table
      [columns]="columns()"
      [data]="data()"
      [loading]="loading()"
      [skeletonRows]="2"
      [totalItems]="totalItems()"
      [sortField]="sortField()"
      [sortDirection]="'asc'"
      [showImagesAction]="showImages()"
      (sortChange)="sortEvent = $event"
      (editClick)="edited = $event"
      (deleteClick)="deleted = $event"
      (imagesClick)="images = $event"
    >
      <ng-template btCell="custom" let-value>
        <span class="custom-cell">{{ value }}</span>
      </ng-template>
    </bt-data-table>
  `,
})
class Host {
  columns = signal<DataTableColumn[]>([]);
  data = signal<Row[]>([]);
  loading = signal(false);
  totalItems = signal(0);
  sortField = signal('');
  showImages = signal(true);

  sortEvent: TableSortEvent | null = null;
  edited: unknown = null;
  deleted: unknown = null;
  images: unknown = null;
}

describe('DataTable', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({ imports: [Host] }).compileComponents();
  });

  function setup(): {
    fixture: ReturnType<typeof TestBed.createComponent<Host>>;
    host: Host;
    element: HTMLElement;
  } {
    const fixture = TestBed.createComponent(Host);
    fixture.detectChanges();
    return {
      fixture,
      host: fixture.componentInstance,
      element: fixture.nativeElement as HTMLElement,
    };
  }

  it('emite sortChange en orden ascendente al pulsar una columna ordenable', () => {
    const { fixture, host, element } = setup();
    host.columns.set([{ key: 'name', label: 'Nombre', sortKey: 'name' }]);
    host.data.set([{ name: 'Laptop' }]);
    fixture.detectChanges();

    const headerButton = element.querySelector('thead button') as HTMLButtonElement;
    headerButton.click();

    expect(host.sortEvent).toEqual({ field: 'name', direction: 'asc' });
  });

  it('no hace clicable una columna sin sortKey', () => {
    const { fixture, host, element } = setup();
    host.columns.set([{ key: 'name', label: 'Nombre' }]);
    fixture.detectChanges();

    const header = element.querySelector('thead th') as HTMLTableCellElement;
    expect(header.querySelector('button')).toBeNull();
    expect(header.getAttribute('aria-sort')).toBeNull();
    expect(header.textContent).toContain('Nombre');
  });

  it('muestra el estado vacío cuando no hay filas', () => {
    const { fixture, host, element } = setup();
    host.columns.set([{ key: 'name', label: 'Nombre' }]);
    fixture.detectChanges();

    expect(element.textContent).toContain('No hay datos disponibles');
    expect(element.textContent).toContain('Sin resultados');
  });

  it('renderiza skeletons y oculta el pie mientras loading es true', () => {
    const { fixture, host, element } = setup();
    host.columns.set([
      { key: 'name', label: 'Nombre' },
      { key: 'qty', label: 'Cantidad', type: 'number' },
    ]);
    host.loading.set(true);
    fixture.detectChanges();

    const skeletons = fixture.debugElement.queryAll(By.directive(Skeleton));
    expect(skeletons.length).toBe(4);
    expect(element.querySelector('tbody')?.textContent).not.toContain('No hay datos disponibles');
    expect(element.textContent).not.toContain('Siguiente');
  });

  it('renderiza una celda stacked con subtítulo e imagen', () => {
    const { fixture, host, element } = setup();
    host.columns.set([
      {
        key: 'name',
        label: 'Producto',
        type: 'stacked',
        subtitleKey: 'sku',
      },
    ]);
    host.data.set([{ name: 'Laptop', sku: 'LAP-01' }]);
    fixture.detectChanges();

    const cell = element.querySelector('tbody td') as HTMLTableCellElement;
    expect(cell.textContent).toContain('Laptop');
    expect(cell.textContent).toContain('LAP-01');
    expect(cell.querySelector('bt-image-thumbnail')).toBeNull();
  });

  it('renderiza una celda badge según el valor booleano', () => {
    const { fixture, host, element } = setup();
    host.columns.set([{ key: 'isActive', label: 'Estado', type: 'badge' }]);
    host.data.set([{ isActive: true }, { isActive: false }]);
    fixture.detectChanges();

    const cells = Array.from(element.querySelectorAll('tbody td'));
    expect(cells[0].textContent).toContain('Activo');
    expect(cells[1].textContent).toContain('Inactivo');
  });

  it('renderiza una celda date con datetime y texto relativo', () => {
    const { fixture, host, element } = setup();
    const createdAt = '2026-11-20T14:00:00';
    host.columns.set([{ key: 'createdAt', label: 'Creado', type: 'date' }]);
    host.data.set([{ createdAt }]);
    fixture.detectChanges();

    const time = element.querySelector('tbody time') as HTMLTimeElement;
    expect(time.getAttribute('datetime')).toBe(createdAt);
    expect(time.getAttribute('title')).toBe(formatFullDate(createdAt));
    expect(time.textContent?.trim()).toBe(formatRelativeDate(createdAt));
  });

  it('aplica el formatter de la columna y el template btCell', () => {
    const { fixture, host, element } = setup();
    host.columns.set([
      { key: 'price', label: 'Precio', type: 'text', formatter: (value) => `$${String(value)}` },
      { key: 'custom', label: 'Custom' },
    ]);
    host.data.set([{ price: 1000, custom: 'valor-custom' }]);
    fixture.detectChanges();

    const cells = Array.from(element.querySelectorAll('tbody td'));
    expect(cells[0].textContent?.trim()).toBe('$1000');
    expect(cells[1].querySelector('.custom-cell')?.textContent?.trim()).toBe('valor-custom');
  });

  it('emite las acciones de la fila', () => {
    const { fixture, host, element } = setup();
    const row = { id: 'prod-1', name: 'Laptop' };
    host.columns.set([
      { key: 'name', label: 'Nombre' },
      { key: 'id', label: 'Acciones', type: 'actions' },
    ]);
    host.data.set([row]);
    fixture.detectChanges();

    (element.querySelector('button[aria-label="Imágenes"]') as HTMLButtonElement).click();
    (element.querySelector('button[aria-label="Editar"]') as HTMLButtonElement).click();
    (element.querySelector('button[aria-label="Eliminar"]') as HTMLButtonElement).click();

    expect(host.images).toEqual(row);
    expect(host.edited).toEqual(row);
    expect(host.deleted).toEqual(row);
  });

  it('oculta la acción de imágenes cuando showImagesAction es false', () => {
    const { fixture, host, element } = setup();
    host.columns.set([{ key: 'id', label: 'Acciones', type: 'actions' }]);
    host.data.set([{ id: 'prod-1' }]);
    host.showImages.set(false);
    fixture.detectChanges();

    expect(element.querySelector('button[aria-label="Imágenes"]')).toBeNull();
    expect(element.querySelector('button[aria-label="Editar"]')).toBeTruthy();
  });
});

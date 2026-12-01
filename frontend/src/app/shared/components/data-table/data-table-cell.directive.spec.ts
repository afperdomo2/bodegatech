import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { By } from '@angular/platform-browser';
import { DataTable } from '../data-table/data-table';
import { BtCellDirective } from './data-table-cell.directive';

@Component({
  standalone: true,
  imports: [DataTable, BtCellDirective],
  template: `
    <bt-data-table
      [columns]="[{ key: 'name', label: 'Nombre' }]"
      [data]="[{ name: 'Laptop Lenovo' }]"
    >
      <ng-template btCell="name" let-value>
        <span class="custom-name">{{ value }}</span>
      </ng-template>
    </bt-data-table>
  `,
})
class Host {}

describe('BtCellDirective', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({ imports: [Host] }).compileComponents();
  });

  function setup() {
    const fixture = TestBed.createComponent(Host);
    fixture.detectChanges();
    const table = fixture.debugElement.query(By.directive(DataTable))
      .componentInstance as DataTable;
    const directives = table.cellTemplates.toArray();
    return { fixture, table, directives };
  }

  it('expone la clave configurada en btCell', () => {
    const { directives } = setup();
    expect(directives.length).toBe(1);
    expect(directives[0].btCell()).toBe('name');
  });

  it('expone el TemplateRef inyectado para cada clave', () => {
    const { table, directives } = setup();
    expect(table.getCellTemplate('name')).toBe(directives[0].templateRef);
    expect(table.getCellTemplate('otra')).toBeNull();
  });

  it('renderiza el template con el valor de la celda', () => {
    const { fixture } = setup();
    const element = fixture.nativeElement as HTMLElement;
    const cell = element.querySelector('tbody td .custom-name');
    expect(cell?.textContent?.trim()).toBe('Laptop Lenovo');
  });
});

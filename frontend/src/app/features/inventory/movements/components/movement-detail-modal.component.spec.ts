import { Component, ViewChild, ViewContainerRef, signal } from '@angular/core';
import type { AfterViewInit } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import type { ComponentFixture } from '@angular/core/testing';
import { movement, movementDetail } from '../../../../../testing/fixtures';
import type { InventoryMovementDto } from '../../../../core/models/responses/movement.responses';
import { MovementDetailModalComponent } from './movement-detail-modal.component';

@Component({
  standalone: true,
  imports: [MovementDetailModalComponent],
  template: `
    <bt-movement-detail-modal [detail]="detail()" [isLoading]="isLoading()" #modal />
    <ng-container #anchor />
  `,
})
class HostComponent implements AfterViewInit {
  readonly detail = signal<InventoryMovementDto | null>(null);
  readonly isLoading = signal(false);

  @ViewChild('modal', { static: true }) modal!: MovementDetailModalComponent;
  @ViewChild('anchor', { static: true, read: ViewContainerRef }) anchor!: ViewContainerRef;

  ngAfterViewInit(): void {
    this.anchor.createEmbeddedView(this.modal.templateRef);
  }
}

describe('MovementDetailModalComponent', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({ imports: [HostComponent] }).compileComponents();
  });

  function setup(): {
    fixture: ComponentFixture<HostComponent>;
    host: HTMLElement;
  } {
    const fixture = TestBed.createComponent(HostComponent);
    fixture.detectChanges();
    fixture.detectChanges();

    return { fixture, host: fixture.nativeElement as HTMLElement };
  }

  it('muestra el skeleton de carga mientras llega el detalle', () => {
    const { fixture, host } = setup();

    fixture.componentInstance.isLoading.set(true);
    fixture.detectChanges();

    expect(host.querySelector('[aria-busy="true"]')).toBeTruthy();
    expect(host.querySelectorAll('bt-skeleton').length).toBeGreaterThan(0);
    expect(host.textContent).toContain('Cargando detalle del movimiento');
  });

  it('renderiza cabecera, bodega, proveedor y filas de productos', () => {
    const { fixture, host } = setup();

    fixture.componentInstance.detail.set(
      movement({ details: [movementDetail({ quantity: 1200 })] }),
    );
    fixture.detectChanges();

    expect(host.textContent).toContain('FAC-001');
    expect(host.textContent).toContain('Bodega principal');
    expect(host.textContent).toContain('BOD-01');
    expect(host.textContent).toContain('Distribuidora Andina');
    expect(host.textContent).toContain('Laptop Lenovo ThinkPad');
    expect(host.textContent).toContain('1.200');
    expect(host.querySelectorAll('tbody tr').length).toBe(1);
  });

  it('muestra el mensaje de proveedor vacío y omite observaciones ausentes', () => {
    const { fixture, host } = setup();

    fixture.componentInstance.detail.set(movement({ supplier: null, observations: null }));
    fixture.detectChanges();

    expect(host.textContent).toContain('Sin proveedor asociado');
    expect(host.textContent).not.toContain('Observaciones');
  });
});

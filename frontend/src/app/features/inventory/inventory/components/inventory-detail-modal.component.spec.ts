import { Component, ViewChild, ViewContainerRef, signal } from '@angular/core';
import type { AfterViewInit } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import type { ComponentFixture } from '@angular/core/testing';
import { inventory } from '../../../../../testing/fixtures';
import type { InventoryDto } from '../../../../core/models/responses/inventory.responses';
import { AuthService } from '../../../../core/auth/auth.service';
import { InventoryDetailModalComponent } from './inventory-detail-modal.component';

@Component({
  standalone: true,
  imports: [InventoryDetailModalComponent],
  template: `
    <bt-inventory-detail-modal [detail]="detail()" [isLoading]="isLoading()" #modal />
    <ng-container #anchor />
  `,
})
class HostComponent implements AfterViewInit {
  readonly detail = signal<InventoryDto | null>(null);
  readonly isLoading = signal(false);

  @ViewChild('modal', { static: true }) modal!: InventoryDetailModalComponent;
  @ViewChild('anchor', { static: true, read: ViewContainerRef }) anchor!: ViewContainerRef;

  ngAfterViewInit(): void {
    this.anchor.createEmbeddedView(this.modal.templateRef);
  }
}

describe('InventoryDetailModalComponent', () => {
  const canViewCosts = signal(false);

  beforeEach(async () => {
    canViewCosts.set(false);
    await TestBed.configureTestingModule({
      imports: [HostComponent],
      providers: [
        {
          provide: AuthService,
          useValue: { can: (permission: string) => permission === 'costs:read' && canViewCosts() },
        },
      ],
    }).compileComponents();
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
    expect(host.textContent).toContain('Cargando detalle del inventario');
  });

  it('renderiza producto, bodega y métricas de stock', () => {
    const { fixture, host } = setup();

    fixture.componentInstance.detail.set(inventory());
    fixture.detectChanges();

    expect(host.textContent).toContain('Laptop Lenovo ThinkPad');
    expect(host.textContent).toContain('SKU: LAP-ELE-0001');
    expect(host.textContent).toContain('Bodega principal');
    expect(host.textContent).toContain('BOD-01');
    expect(host.textContent).toContain('Reservado');
    expect(host.textContent).toContain('Disponible');
    expect(host.querySelector('[aria-busy="true"]')).toBeNull();
  });

  it('marca stock bajo cuando la cantidad no supera el mínimo', () => {
    const { fixture, host } = setup();

    fixture.componentInstance.detail.set(inventory({ quantity: 2 }));
    fixture.detectChanges();

    expect(host.textContent).toContain('Stock bajo');
  });

  it('oculta el precio de costo a un rol sin permiso', () => {
    const { fixture, host } = setup();

    fixture.componentInstance.detail.set(inventory());
    fixture.detectChanges();

    expect(host.textContent).not.toContain('Precio costo');
  });

  it('muestra el precio de costo a un rol con permiso', () => {
    canViewCosts.set(true);
    const { fixture, host } = setup();

    fixture.componentInstance.detail.set(inventory());
    fixture.detectChanges();

    expect(host.textContent).toContain('Precio costo');
  });

  it('indica que no hay movimientos cuando el detalle no registra fecha', () => {
    const { fixture, host } = setup();

    fixture.componentInstance.detail.set(inventory({ lastMovementAt: null }));
    fixture.detectChanges();

    expect(host.textContent).toContain('Sin movimientos');
    expect(host.textContent).not.toContain('Stock bajo');
  });
});

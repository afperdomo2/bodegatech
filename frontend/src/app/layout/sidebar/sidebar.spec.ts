import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { AuthService } from '../../core/auth/auth.service';
import { SidebarComponent } from './sidebar';

function setViewportWidth(width: number): void {
  Object.defineProperty(window, 'innerWidth', {
    writable: true,
    configurable: true,
    value: width,
  });
}

describe('SidebarComponent', () => {
  const permissions = signal<ReadonlySet<string>>(
    new Set(['reports:read', 'users:manage', 'movements:register', 'products:write']),
  );

  beforeEach(async () => {
    permissions.set(
      new Set(['reports:read', 'users:manage', 'movements:register', 'products:write']),
    );
    await TestBed.configureTestingModule({
      imports: [SidebarComponent],
      providers: [
        provideRouter([]),
        {
          provide: AuthService,
          useValue: { can: (permission: string) => permissions().has(permission) },
        },
      ],
    }).compileComponents();
  });

  afterEach(() => setViewportWidth(1024));

  it('renderiza los enlaces de los menús principal, inventario y parametrización', () => {
    const fixture = TestBed.createComponent(SidebarComponent);
    fixture.detectChanges();

    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';

    expect(text).toContain('Dashboard');
    expect(text).toContain('Administración');
    expect(text).toContain('Inventario');
    expect(text).toContain('Productos');
    expect(text).toContain('Proveedores');
    expect(text).toContain('Bodegas');
    expect(text).not.toContain('Soporte');
    expect(text).not.toContain('Configuración');

    const links = (fixture.nativeElement as HTMLElement).querySelectorAll('a');
    expect(links.length).toBe(12);
  });

  it('oculta Administración, Reportes y el CTA a un OPERADOR', () => {
    permissions.set(new Set(['movements:register']));
    const fixture = TestBed.createComponent(SidebarComponent);
    fixture.detectChanges();

    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
    const links = (fixture.nativeElement as HTMLElement).querySelectorAll('a');

    expect(text).not.toContain('Administración');
    expect(text).not.toContain('Reportes');
    expect(text).not.toContain('Añadir Producto');
    expect(text).toContain('Registrar Movimiento');
    expect(links.length).toBe(9);
  });

  it('emite sidebarToggled al pulsar el botón de cierre', () => {
    const fixture = TestBed.createComponent(SidebarComponent);
    fixture.detectChanges();
    const spy = vi.fn();
    fixture.componentInstance.sidebarToggled.subscribe(spy);

    const closeButton = (fixture.nativeElement as HTMLElement).querySelector<HTMLButtonElement>(
      'button[aria-label="Close sidebar"]',
    );
    closeButton?.click();

    expect(spy).toHaveBeenCalledTimes(1);
  });

  it('cierra el sidebar al navegar en viewport móvil', () => {
    setViewportWidth(500);
    const fixture = TestBed.createComponent(SidebarComponent);
    fixture.detectChanges();
    const spy = vi.fn();
    fixture.componentInstance.sidebarToggled.subscribe(spy);

    fixture.componentInstance.closeSidebarOnMobile();

    expect(spy).toHaveBeenCalledTimes(1);
  });

  it('no cierra el sidebar al navegar en viewport de escritorio', () => {
    setViewportWidth(1280);
    const fixture = TestBed.createComponent(SidebarComponent);
    fixture.detectChanges();
    const spy = vi.fn();
    fixture.componentInstance.sidebarToggled.subscribe(spy);

    fixture.componentInstance.closeSidebarOnMobile();

    expect(spy).not.toHaveBeenCalled();
  });

  it('refleja el estado abierto del sidebar con isSidebarOpen', () => {
    const fixture = TestBed.createComponent(SidebarComponent);
    fixture.componentRef.setInput('isSidebarOpen', true);
    fixture.detectChanges();

    const aside = (fixture.nativeElement as HTMLElement).querySelector('aside');
    expect(aside?.className).toContain('max-md:translate-x-0');
  });
});

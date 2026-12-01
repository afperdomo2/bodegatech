import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { MainLayoutComponent } from './main-layout';

describe('MainLayoutComponent', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [MainLayoutComponent],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
  });

  it('crea el layout y arranca con el sidebar cerrado', () => {
    const fixture = TestBed.createComponent(MainLayoutComponent);
    fixture.detectChanges();

    expect(fixture.componentInstance).toBeTruthy();
    expect(fixture.componentInstance.sidebarOpen()).toBe(false);
  });

  it('alterna el sidebar con toggleSidebar', () => {
    const fixture = TestBed.createComponent(MainLayoutComponent);
    fixture.detectChanges();

    fixture.componentInstance.toggleSidebar();
    expect(fixture.componentInstance.sidebarOpen()).toBe(true);

    fixture.componentInstance.toggleSidebar();
    expect(fixture.componentInstance.sidebarOpen()).toBe(false);
  });

  it('cierra el sidebar con closeSidebar', () => {
    const fixture = TestBed.createComponent(MainLayoutComponent);
    fixture.componentInstance.toggleSidebar();

    fixture.componentInstance.closeSidebar();

    expect(fixture.componentInstance.sidebarOpen()).toBe(false);
  });

  it('renderiza modal y toast fuera del contenido de la ruta', () => {
    const fixture = TestBed.createComponent(MainLayoutComponent);
    fixture.detectChanges();

    const root = fixture.nativeElement as HTMLElement;
    const main = root.querySelector('main');

    expect(root.querySelector('router-outlet')).toBeTruthy();
    expect(main?.querySelector('bt-modal')).toBeNull();
    expect(main?.querySelector('bt-toast')).toBeNull();
    expect(root.querySelector('bt-modal')).toBeTruthy();
    expect(root.querySelector('bt-toast')).toBeTruthy();
  });
});

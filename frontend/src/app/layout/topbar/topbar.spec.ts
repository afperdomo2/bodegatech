import { TestBed } from '@angular/core/testing';
import { TopbarComponent } from './topbar';

describe('TopbarComponent', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [TopbarComponent],
    }).compileComponents();
  });

  it('muestra el nombre del usuario y su inicial', () => {
    const fixture = TestBed.createComponent(TopbarComponent);
    fixture.detectChanges();

    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';

    expect(text).toContain('J. Doe');
    expect(text).toContain('Administrador');
    expect(text).toContain('J');
  });

  it('emite sidebarToggled al pulsar el botón de menú', () => {
    const fixture = TestBed.createComponent(TopbarComponent);
    fixture.detectChanges();
    const spy = vi.fn();
    fixture.componentInstance.sidebarToggled.subscribe(spy);

    const button = (fixture.nativeElement as HTMLElement).querySelector<HTMLButtonElement>(
      'button[aria-label="Toggle sidebar"]',
    );
    button?.click();

    expect(spy).toHaveBeenCalledTimes(1);
  });

  it('expone la acción onToggleSidebar de forma directa', () => {
    const fixture = TestBed.createComponent(TopbarComponent);
    const spy = vi.fn();
    fixture.componentInstance.sidebarToggled.subscribe(spy);

    fixture.componentInstance.onToggleSidebar();

    expect(spy).toHaveBeenCalledTimes(1);
  });
});

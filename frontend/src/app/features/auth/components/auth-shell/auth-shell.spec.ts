import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { AuthShellComponent } from './auth-shell';

@Component({
  standalone: true,
  imports: [AuthShellComponent],
  template: `
    <bt-auth-shell title="Iniciar sesión" subtitle="Accede a tu cuenta">
      <p id="projected-content">Contenido del formulario</p>
    </bt-auth-shell>
  `,
})
class Host {}

describe('AuthShellComponent', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({ imports: [Host] }).compileComponents();
  });

  it('renderiza la marca, el título, el subtítulo y el contenido proyectado', () => {
    const fixture = TestBed.createComponent(Host);
    fixture.detectChanges();
    const element = fixture.nativeElement as HTMLElement;

    expect(element.querySelector('bt-logo-mark')).toBeTruthy();
    expect(element.textContent).toContain('BodegaTech');
    expect(element.textContent).toContain('Iniciar sesión');
    expect(element.textContent).toContain('Accede a tu cuenta');
    expect(element.querySelector('#projected-content')).toBeTruthy();
    expect(element.textContent).toContain(String(new Date().getFullYear()));
  });
});

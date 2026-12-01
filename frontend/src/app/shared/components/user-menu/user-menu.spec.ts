import { TestBed } from '@angular/core/testing';
import { UserMenu } from './user-menu';
import type { AuthUser } from '../../../core/models/auth.models';

describe('UserMenu', () => {
  const user: AuthUser = {
    id: 'user-1',
    name: 'Ana Pérez',
    email: 'ana@bodegatech.local',
    roles: ['ADMIN', 'OPERADOR'],
    isActive: true,
    lastLoginAt: null,
    createdAt: '2026-11-30T12:00:00',
  };

  function setup(): ReturnType<typeof TestBed.createComponent<UserMenu>> {
    const fixture = TestBed.createComponent(UserMenu);
    fixture.componentRef.setInput('user', user);
    fixture.detectChanges();
    return fixture;
  }

  function menuItems(fixture: ReturnType<typeof setup>): HTMLButtonElement[] {
    return Array.from(
      (fixture.nativeElement as HTMLElement).querySelectorAll<HTMLButtonElement>(
        '[role="menuitem"]',
      ),
    );
  }

  it('muestra la identidad y los roles del usuario', () => {
    const fixture = setup();
    fixture.componentInstance.open();
    fixture.detectChanges();
    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';

    expect(text).toContain('Ana Pérez');
    expect(text).toContain('ana@bodegatech.local');
    expect(text).toContain('Administrador');
    expect(text).toContain('Operador');
  });

  it('abre y cierra el menú con el disparador', () => {
    const fixture = setup();
    const trigger = (fixture.nativeElement as HTMLElement).querySelector<HTMLButtonElement>(
      'button[aria-haspopup="menu"]',
    );

    trigger?.click();
    fixture.detectChanges();
    expect(fixture.componentInstance.isOpen()).toBe(true);
    expect(menuItems(fixture)).toHaveLength(2);

    trigger?.click();
    fixture.detectChanges();
    expect(fixture.componentInstance.isOpen()).toBe(false);
  });

  it('emite profileSelected y cierra el menú', () => {
    const fixture = setup();
    const spy = vi.fn();
    fixture.componentInstance.profileSelected.subscribe(spy);

    fixture.componentInstance.open();
    fixture.detectChanges();
    menuItems(fixture)[0].click();

    expect(spy).toHaveBeenCalledTimes(1);
    expect(fixture.componentInstance.isOpen()).toBe(false);
  });

  it('emite logoutSelected y no lo hace mientras cierra sesión', () => {
    const fixture = setup();
    const spy = vi.fn();
    fixture.componentInstance.logoutSelected.subscribe(spy);

    fixture.componentInstance.open();
    fixture.detectChanges();
    menuItems(fixture)[1].click();
    expect(spy).toHaveBeenCalledTimes(1);

    fixture.componentRef.setInput('isLoggingOut', true);
    fixture.detectChanges();
    fixture.componentInstance.selectLogout();
    expect(spy).toHaveBeenCalledTimes(1);
  });

  it('cierra con Escape', () => {
    const fixture = setup();
    fixture.componentInstance.open();
    fixture.detectChanges();

    const panel = (fixture.nativeElement as HTMLElement).querySelector('[role="menu"]');
    panel?.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape', bubbles: true }));

    expect(fixture.componentInstance.isOpen()).toBe(false);
  });

  it('navega entre acciones con las flechas', () => {
    const fixture = setup();
    fixture.componentInstance.open();
    fixture.detectChanges();
    const items = menuItems(fixture);

    items[1].focus();
    fixture.componentInstance.onPanelKeydown(new KeyboardEvent('keydown', { key: 'ArrowUp' }));
    expect(document.activeElement).toBe(items[0]);

    fixture.componentInstance.onPanelKeydown(new KeyboardEvent('keydown', { key: 'End' }));
    expect(document.activeElement).toBe(items[1]);
  });

  it('cierra al hacer clic fuera', () => {
    const fixture = setup();
    fixture.componentInstance.open();
    fixture.detectChanges();

    document.body.click();
    fixture.detectChanges();

    expect(fixture.componentInstance.isOpen()).toBe(false);
  });
});

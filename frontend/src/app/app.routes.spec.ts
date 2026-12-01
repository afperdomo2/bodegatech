import type { Route, Routes } from '@angular/router';
import { routes } from './app.routes';
import { MainLayoutComponent } from './layout/main-layout/main-layout';

function findRoute(path: string): Route {
  const route = routes.find((candidate) => candidate.path === path);
  if (!route) {
    throw new Error(`Ruta no encontrada: ${path}`);
  }
  return route;
}

function layoutChildren(): Route[] {
  return findRoute('').children ?? [];
}

function findChild(path: string): Route {
  const route = layoutChildren().find((candidate) => candidate.path === path);
  if (!route) {
    throw new Error(`Ruta hija no encontrada: ${path}`);
  }
  return route;
}

describe('app routes', () => {
  it('define login, registro y el layout raíz como rutas de primer nivel', () => {
    expect(routes.filter((route) => route.path !== '**').map((route) => route.path)).toEqual([
      'login',
      'register',
      '',
    ]);
  });

  it('login y registro cargan sus componentes de forma perezosa', () => {
    for (const path of ['login', 'register']) {
      const route = findRoute(path);

      expect(typeof route.loadComponent).toBe('function');
      expect(route.loadChildren).toBeUndefined();
      expect(route.canActivate?.length).toBe(1);
    }
  });

  it('el layout raíz monta MainLayoutComponent con las secciones principales', () => {
    const layout = findRoute('');

    expect(layout.component).toBe(MainLayoutComponent);
    expect(layout.canActivate?.length).toBe(1);
    expect(layoutChildren().map((route) => route.path)).toEqual([
      'dashboard',
      'inventory',
      'reports',
      'profile',
      'admin',
      'parametrization',
      '',
    ]);
  });

  it('todas las secciones del layout usan loadChildren perezoso', () => {
    const sections = layoutChildren().filter((route) => route.path !== '');

    expect(sections).toHaveLength(6);
    for (const section of sections) {
      expect(typeof section.loadChildren).toBe('function');
      expect(section.loadComponent).toBeUndefined();
    }
  });

  it('la ruta vacía del layout redirige a dashboard con coincidencia completa', () => {
    const index = findChild('');

    expect(index.redirectTo).toBe('dashboard');
    expect(index.pathMatch).toBe('full');
  });

  it('el wildcard redirige a dashboard', () => {
    const wildcard = findRoute('**');

    expect(wildcard.redirectTo).toBe('dashboard');
  });

  it('cada loadChildren resuelve a un arreglo de rutas', async () => {
    const lazyRoutes = layoutChildren().filter((route) => typeof route.loadChildren === 'function');

    expect(lazyRoutes.length).toBe(6);
    for (const route of lazyRoutes) {
      const loaded = (await route.loadChildren?.()) as Routes;
      expect(Array.isArray(loaded)).toBe(true);
      expect(loaded.length).toBeGreaterThan(0);
    }
  });
});

/**
 * Stubs de APIs de navegador que jsdom no implementa.
 * Llamar en `beforeEach` y limpiar en `afterEach` con `vi.restoreAllMocks()`
 * o restaurando manualmente cuando corresponda.
 */

/** Stub mínimo de `matchMedia` (dashboard, reports). */
export function stubMatchMedia(matches = false): void {
  Object.defineProperty(window, 'matchMedia', {
    writable: true,
    configurable: true,
    value: (query: string) => ({
      matches,
      media: query,
      onchange: null,
      addListener: () => undefined,
      removeListener: () => undefined,
      addEventListener: () => undefined,
      removeEventListener: () => undefined,
      dispatchEvent: () => false,
    }),
  });
}

/** Stub de `ResizeObserver` (componentes con gráficas o medición). */
export function stubResizeObserver(): void {
  class ResizeObserverStub {
    observe(): void {
      /* noop */
    }
    unobserve(): void {
      /* noop */
    }
    disconnect(): void {
      /* noop */
    }
  }

  Object.defineProperty(globalThis, 'ResizeObserver', {
    writable: true,
    configurable: true,
    value: ResizeObserverStub,
  });
}

/** Stub de `URL.createObjectURL`/`revokeObjectURL` (previews de imágenes). */
export function stubCreateObjectUrl(url = 'blob:preview'): void {
  Object.defineProperty(URL, 'createObjectURL', {
    writable: true,
    configurable: true,
    value: () => url,
  });
  Object.defineProperty(URL, 'revokeObjectURL', {
    writable: true,
    configurable: true,
    value: () => undefined,
  });
}

/** Contexto 2D falso para `canvas.getContext('2d')` (Chart.js). */
export function stubCanvasContext(): void {
  const context = {
    canvas: null,
    clearRect: () => undefined,
    fillRect: () => undefined,
    beginPath: () => undefined,
    closePath: () => undefined,
    stroke: () => undefined,
    fill: () => undefined,
    moveTo: () => undefined,
    lineTo: () => undefined,
    arc: () => undefined,
    measureText: () => ({ width: 0 }),
    save: () => undefined,
    restore: () => undefined,
    translate: () => undefined,
    scale: () => undefined,
  };

  Object.defineProperty(HTMLCanvasElement.prototype, 'getContext', {
    writable: true,
    configurable: true,
    value: () => context,
  });
}

/** Stub de `scrollIntoView`, usado al enfocar elementos dentro de modales. */
export function stubScrollIntoView(): void {
  Object.defineProperty(Element.prototype, 'scrollIntoView', {
    writable: true,
    configurable: true,
    value: () => undefined,
  });
}

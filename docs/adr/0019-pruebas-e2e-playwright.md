# ADR-0019: Pruebas E2E con Playwright contra backend real

- **Estado:** Aceptada
- **Fecha:** 2026-12-02
- **Decisores:** Equipo BodegaTech
- **Relacionado:** ADR-0006 (Testcontainers), ADR-0010 (sesión `HttpOnly`), ADR-0035 (datos semilla solo en desarrollo), ADR-0017 (Codecov)

## Contexto

El frontend tiene 103 archivos y 624 tests de Vitest con 87.8% de líneas cubiertas,
pero todos mockean `ApiService`. Ningún test cruza el límite con el backend real, así
que quedan sin verificar las costuras que más rompen en producción: la cookie de
sesión `HttpOnly`, el token CSRF, CORS con credenciales, los guards al recargar y los
contratos reales (`PagedResponse`, `ProblemDetail`).

`docs/frontend/testing.md` registraba esta ausencia como deuda conocida. Se quiere
una suite pequeña, determinista y aislada de la base de desarrollo, sin tocar el flujo
de AWS/S3 (presigned URLs, subida y borrado de imágenes), que requiere credenciales
reales y no aporta valor al objetivo.

## Decisión

«Añadimos una suite E2E de humo con `@playwright/test` contra el backend real, con
PostgreSQL aislado en `compose.e2e.yml`, datos deterministas del seed y ejecución en
CI nightly/manual/label — no bloqueante en PRs.»

- Suite de 6 specs y 17 tests: auth, navegación por rol, dashboard, listado de
  productos, edición de producto e inventario.
- La API se arranca fuera de Playwright (script `scripts/e2e.sh`) con perfil `dev`
  apuntando a `bodegatech_e2e` en `:5433`; el seed de Liquibase y el bootstrap de
  ADMIN son la fuente de datos.
- La autenticación se resuelve una vez por API y se reutiliza vía `storageState`
  (`admin.json` y `operator.json`). El test de logout crea su propia sesión para no
  invalidar la compartida.
- Datos de escritura con sufijo único y teardown por API; `workers: 1`.
- El flujo de imágenes/S3 queda explícitamente fuera del alcance.
- CI: `.github/workflows/frontend-e2e.yml` en nightly, `workflow_dispatch` y PRs con
  label `run-e2e`. Se promoverá a obligatorio tras demostrar <2% de fallos en ~20
  ejecuciones.

## Alternativas consideradas

| Alternativa | Pros | Contras | Por qué no |
|---|---|---|---|
| E2E mockeado con `page.route()` | Rápido en CI y sin base de datos | Duplica lo que ya cubren los 624 tests de Vitest y no valida cookies/CSRF/CORS | No aporta el valor que motiva la suite |
| Reutilizar la base de desarrollo | Cero infraestructura nueva | Los tests ensucian el catálogo local y compiten con el seed; `down -v` borra datos del desarrollador | Riesgo alto y resultados no deterministas |
| Híbrido: humo real + flujos mockeados | Cobertura amplia | Más mantenimiento y dos modelos mentales | Se puede añadir después sin cambiar la base |
| Ejecutar solo en local | Cero coste de CI | Nadie lo corre; no detecta regresiones tras el merge | La suite debe ser fuente de verdad en CI |
| Bloqueante en cada PR desde el día 1 | Máxima protección | ~4–5 min por PR y flakiness inicial | Se promueve cuando haya evidencia de estabilidad |

## Consecuencias

- **Positivas:**
  - Se validan cookies, CSRF, CORS, guards y contratos reales por primera vez.
  - La base E2E no puede tocar la de desarrollo: proyecto, red, volumen y puerto propios.
  - El coste en PRs es cero mientras no se añada la label `run-e2e`.
  - Los tests de escritura son reutilizables: crean y borran sus propios productos.
- **Negativas / deuda asumida:**
  - El job E2E tarda ~4–5 min en frío y necesita Java 25, Node 22, Docker y Chromium.
  - Requiere el puerto `:8080` libre en local; `scripts/e2e.sh` falla con un mensaje
    claro si el backend de desarrollo está corriendo.
  - Flujo de imágenes/S3 sin cobertura E2E.
  - La sesión de Spring es en memoria: el `storageState` caduca si se reinicia el
    backend, por eso el setup se ejecuta en cada corrida.
- **Neutras:**
  - `docs/frontend/testing.md` pasa a documentar también la suite E2E.
  - `angular.json` lintea `e2e/**` y `playwright.config.ts`, así que `pnpm build`
    valida también la suite.

## Referencias

- [`docs/frontend/testing.md`](../frontend/testing.md) — inventario, comandos y aislamiento.
- [`frontend/playwright.config.ts`](../../frontend/playwright.config.ts) — configuración.
- [`scripts/e2e.sh`](../../scripts/e2e.sh) — orquestación local y CI.
- [Playwright — Authentication](https://playwright.dev/docs/auth)
- [Playwright — Test configuration](https://playwright.dev/docs/test-configuration)

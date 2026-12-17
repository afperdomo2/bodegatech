# Testing del frontend — estado y referencia

> [← Documentación](../README.md) · [Frontend](README.md)

> Documento vivo. Es la fuente de verdad versionada del testing del frontend
> (Vitest + `@angular/build:unit-test` y Playwright E2E): inventario, convenciones,
> cobertura y deuda conocida. El reporte HTML vive en `frontend/coverage/` (ignorado por Git).
>
> **Backend:** ver [`docs/backend/testing.md`](../backend/testing.md).

Última actualización: **2026-12-04**

## 1. Estado actual

| Métrica | Valor |
|---|---|
| Archivos de test | 104 |
| Tests definidos | 644 |
| Tests ejecutados | 644 |
| Tests omitidos | 0 |
| Fallos | 0 |
| Cobertura de líneas | 87.93% (4410/5015) |
| Cobertura de ramas | 82.02% (3067/3739) |
| Cobertura de statements | 87.03% (5469/6284) |
| Cobertura de funciones | 82.55% (1183/1433) |
| Umbral | 85% líneas / 75% ramas (+ 80 statements / 75 funciones) |

Verificado con `pnpm test:coverage` (Vitest 4.1.5, v8).
Duración aproximada: **13 s** incluyendo el reporte de cobertura.

Sobre **todo** `src/**` la cobertura se mantiene por encima del umbral configurado; el reporte se genera con `pnpm test:coverage`.

### Distribución por capa

| Capa | Archivos | Tests | Dónde |
|---|---:|---:|---|
| Servicios HTTP | 12 | 77 | `core/services/*.spec.ts` |
| Auth y seguridad | 6 | 28 | `core/auth/*.spec.ts`, `core/auth/permissions.spec.ts`, `features/auth/components/auth-shell` |
| State services | 11 | 95 | `features/**/state/*.spec.ts` |
| Servicios de UI | 2 | 16 | `shared/services/{modal,toast}.service.spec.ts` |
| Utilidades, constantes e interceptor | 4 | 38 | `core/utils`, `core/constants`, `core/interceptors` |
| Configuración runtime | 1 | 4 | `core/config/*.spec.ts` |
| Componentes compartidos y layout | 22 | 108 | `shared/components`, `core/components`, `layout` |
| Forms y modales de feature | 23 | 111 | `features/**/components/*.spec.ts` |
| Páginas smart | 14 | 143 | `features/**/pages/*.spec.ts` |
| Rutas y root | 9 | 22 | `app.routes`, `app`, `features/**/*.routes.spec.ts` |
| **Total** | **104** | **644** | |

### Definición de terminado (DoD)

- [ ] Componente, página, state service o servicio HTTP nuevo → su `*.spec.ts`.
- [ ] Bug corregido → test de regresión que falle sin el arreglo.
- [ ] `pnpm test` en verde y `pnpm build` (lint) en verde.
- [ ] Si cambias un flujo cubierto por E2E (auth, navegación, dashboard, listados,
      edición de producto o inventario), actualiza su spec en `frontend/e2e/specs/`.
- [ ] Si cambia la cobertura, actualizar la sección 3 y el inventario.
- [ ] Sin tests `skipped` ni `it.only`.

## 2. Inventario de suites

### Servicios HTTP (12 archivos, 77 tests)

| Archivo | Tests | Qué cubre |
|---|---:|---|
| `core/services/api.spec.ts` | 8 | URL base en los 5 verbos, body, cabeceras opcionales y propagación de errores |
| `core/services/product.service.spec.ts` | 8 | Listado con defaults y `isActive`, stats, detalle, CRUD |
| `core/services/unit.service.spec.ts` | 10 | Filtros (`isActive`/`isBase`/`type`), base units, CRUD, `related` |
| `core/services/category.service.spec.ts` | 8 | Listado, stats, detalle, CRUD |
| `core/services/supplier.service.spec.ts` | 8 | Listado, stats, detalle, CRUD |
| `core/services/warehouse.service.spec.ts` | 8 | Listado, stats, detalle, CRUD |
| `core/services/inventory.service.spec.ts` | 6 | Filtros por bodega/producto/stock bajo, stats, detalle |
| `core/services/movement.service.spec.ts` | 5 | Listado paginado, create con y sin `Idempotency-Key`, detalle |
| `core/services/product-image.service.spec.ts` | 6 | Presigned, PUT a S3, confirm, set-main, delete |
| `core/services/user.service.spec.ts` | 6 | Listado, stats, detalle y CRUD |
| `core/services/dashboard.service.spec.ts` | 2 | Resumen con 7 días por defecto y días explícitos |
| `core/services/report.service.spec.ts` | 2 | Reporte con 30 días por defecto y periodo explícito |

### Auth y seguridad (6 archivos, 28 tests)

| Archivo | Tests | Qué cubre |
|---|---:|---|
| `core/auth/auth.service.spec.ts` | 9 | Login, registro, restauración, perfil, contraseña, logout, limpieza y `can()` |
| `core/auth/permissions.spec.ts` | 4 | Matriz de permisos de los cuatro roles |
| `core/auth/auth.guard.spec.ts` | 6 | `authGuard`, `guestGuard`, `returnUrl` y open redirects |
| `core/auth/auth.interceptor.spec.ts` | 5 | Credenciales, CSRF, S3, 401 y exclusión de auth endpoints |
| `core/auth/role.guard.spec.ts` | 3 | Roles permitidos, denegación y redirección |
| `features/auth/components/auth-shell/auth-shell.spec.ts` | 1 | Marca, título, subtítulo y contenido proyectado |

### State services y servicios de UI (13 archivos, 111 tests)

| Archivo | Tests | Qué cubre |
|---|---:|---|
| `products/state/product-state.service.spec.ts` | 14 | Loading, errores, paginación, deps del form, `loadProductById` |
| `units/state/unit-state.service.spec.ts` | 11 | Idem + unidades base y relacionadas |
| `warehouses/state/warehouse-state.service.spec.ts` | 10 | Listado, stats, CRUD, errores |
| `categories/state/category-state.service.spec.ts` | 10 | Idem |
| `suppliers/state/supplier-state.service.spec.ts` | 9 | Idem |
| `movements-register/state/*.spec.ts` | 13 | Opciones del formulario, `createMovement`, errores y ciclo de vida de la clave de idempotencia |
| `inventory/state/inventory-state.service.spec.ts` | 7 | Filtros, paginación, detalle |
| `movements/state/movement-state.service.spec.ts` | 6 | Filtros, detalle |
| `admin/users/state/user-state.service.spec.ts` | 5 | Listado, errores, CRUD y detalle |
| `dashboard/state/dashboard-state.service.spec.ts` | 5 | Carga, recarga con datos previos, error normalizado y vacío |
| `reports/state/report-state.service.spec.ts` | 5 | Carga por periodo, recarga con datos previos, error y ranking vacío |
| `shared/services/modal.service.spec.ts` | 8 | `open` con config/TemplateRef, `confirm`, `cancel`, `isLoading` |
| `shared/services/toast.service.spec.ts` | 8 | Cola, auto-dismiss con fake timers, dismiss/clear |

### Utilidades, constantes e interceptor (5 archivos, 42 tests)

| Archivo | Tests | Qué cubre |
|---|---:|---|
| `core/utils/date.utils.spec.ts` | 15 | Formatos absolutos y relativos, años, fake timers |
| `core/utils/query-params.utils.spec.ts` | 9 | Normalización de page/status/sort/dir/boolean, `statusToIsActive` |
| `core/constants/constants.spec.ts` | 9 | Labels, options, `isStockIncrease` y fallbacks de movimientos y unidades |
| `core/interceptors/error.interceptor.spec.ts` | 5 | `ProblemDetail` → `AppError`: 400, 404, 409, 500, sin body |
| `core/config/runtime-config.service.spec.ts` | 4 | Carga de `config.json`, override de valores y fallback a `environment` |

### Componentes compartidos y layout (22 archivos, 108 tests)

| Archivo | Tests | Qué cubre |
|---|---:|---|
| `shared/components/data-table/data-table.spec.ts` | 10 | Sorting, columnas, empty state, skeleton, formatters, `btCell` |
| `shared/components/rich-select/rich-select.component.spec.ts` | 10 | Apertura, búsqueda, selección, limpiar, sin resultados |
| `shared/components/modal/modal.spec.ts` | 6 | Título, tamaño, footer, confirm/cancel |
| `shared/components/dropdown-menu/dropdown-menu.spec.ts` | 5 | Abrir/cerrar, Escape, click fuera, emisión |
| `shared/components/{button,skeleton,toggle}` | 10 | Emisión de click, variantes, `aria-pressed` |
| `shared/components/{toast,search-input,segmented-control}` | 18 | Tipos y dismiss, búsqueda con debounce y limpieza, selección |
| `shared/components/{badge,stat-card,page-header,image-thumbnail,movement-type-badge,logo-mark}` | 19 | Render, variantes, `trendTone`, fallback de imagen, slots |
| `shared/components/data-table/data-table-cell.directive.spec.ts` | 3 | Directiva `btCell` |
| `core/components/toggle-switch.component.spec.ts` | 4 | Checkbox, disabled, emisión |
| `shared/components/user-menu/user-menu.spec.ts` | 7 | Identidad, roles, apertura, teclado, clic fuera y emisiones |
| `layout/{main-layout,sidebar,topbar}.spec.ts` | 16 | Estructura, enlaces, roles, perfil, logout y modal/toast fuera del outlet |

### Forms y modales de feature (23 archivos, 113 tests)

| Archivo | Tests | Qué cubre |
|---|---:|---|
| `products/components/product-form.component.spec.ts` | 8 | Validaciones, SKU read-only en edición, `fieldErrors`, `formChange` |
| `products/components/product-images-modal.component.spec.ts` | 13 | Presigned + PUT + confirm, marcar principal, borrar, validación de archivo |
| `products/components/{create,edit,delete}-modal` | 4+8+3 | Estado inicial, precarga de detalle, confirmación |
| `units/components/{unit-form,edit,create,delete,related-table}` | 7+6+3+3+4 | Idem + tabla relacionada |
| `suppliers/components/{form,create,edit,delete}` | 5+3+5+3 | Idem |
| `warehouses/components/{form,create,edit,delete}` | 5+3+5+3 | Idem |
| `inventory/movements-register/components/movement-items-form` | 8 | Ítems, cantidades, totales, errores |
| `inventory/{inventory,movements}/components/*-detail-modal` | 6+3 | Render de detalle, loading y costo oculto por rol |
| `admin/users/components/user-form` | 4 | Validación, roles, lockAccess y sincronización |
| `admin/users/components/user-create-modal` | 1 | Template y formulario interno |

### Páginas smart (14 archivos, 143 tests)

| Archivo | Tests | Qué cubre |
|---|---:|---|
| `parametrization/products/pages/products` | 19 | URL ↔ tabla, paginación, filtros, búsqueda, orden, edición con detalle fresco, vacío, error y modo solo lectura |
| `parametrization/units/pages/units` | 13 | Idem + unidades base/derivadas |
| `parametrization/categories/pages/categories` | 12 | Idem + validación de nombre |
| `parametrization/suppliers/pages/suppliers` | 9 | Idem |
| `parametrization/warehouses/pages/warehouses` | 9 | Idem |
| `inventory/inventory/pages/inventory` | 13 | Filtros por bodega/stock, búsqueda, paginación, detalle |
| `inventory/movements/pages/movements` | 10 | Búsqueda, orden, URL, detalle |
| `inventory/movements-register/pages/movement-register` | 9 | Carrito vacío, agregar ítem, éxito y ajustes ocultos por rol |
| `admin/users/pages/users` | 6 | Render, estado vacío, chips de filtros, navegación de búsqueda y modal |
| `profile/pages/profile` | 11 | Datos personales, validación, cambio de contraseña y errores del backend |
| `dashboard/pages/dashboard` | 9 | KPIs reales, valor oculto a OPERADOR, actividad, serie del chart, skeletons, error y `destroy` |
| `reports/pages/reports` | 11 | KPIs reales, ranking con nombre, cambio de periodo, skeletons, error y chart |
| `auth/pages/login` | 7 | Render, validación, loading, error, toggle y sesión expirada |
| `auth/pages/register` | 5 | Render, validación, contraseñas, registro + login y conflicto |

### Rutas y root (9 archivos, 20 tests)

`app.routes.spec.ts` (7, incluye resolución de los 6 `loadChildren`), `app.spec.ts` (2),
`authRoutes` (2), `DASHBOARD_ROUTES`, `REPORTS_ROUTES`, `ADMIN_ROUTES`,
`PARAMETRIZATION_ROUTES` (2), `INVENTORY_ROUTES` (3),
`MOVEMENTS_REGISTER_ROUTES` (1).

## 3. Cobertura

### Por capa

| Grupo | Líneas | Ramas | Archivos |
|---|---:|---:|---:|
| `core/services` | 99.2% | 94.8% | 12 |
| `core/auth` | 97.6% | 91.3% | 5 |
| `core/utils` | 100% | 100% | 2 |
| `core/constants` | 100% | 92.3% | 3 |
| `core/interceptors` | 100% | 72.7% | 1 |
| `core/config` | 100% | 100% | 1 |
| `core/components` | 100% | 100% | 1 |
| `shared/services` | 100% | 100% | 2 |
| `shared/components` | 92.4% | 90.7% | 18 |
| `features/state` | 96.5% | 89.6% | 11 |
| `features/components` | 90.1% | 80.9% | 25 |
| `features/pages` | 74.7% | 72.4% | 14 |
| `features/routes` | 86.7% | n/a | 8 |
| `layout` | 97.4% | 97.9% | 3 |
| `app.routes.ts` / `app.ts` | 100% | 90% | 2 |
| `core/models` | n/a (interfaces) | n/a | 22 |

### Zonas sin cubrir (top 10 por líneas)

| Archivo | Líneas sin cubrir / total | Causa |
|---|---:|---|
| `admin/users/pages/users.ts` | 84 / 162 | Handlers de modales, CRUD, orden/paginación y ramas de error no ejercitados |
| `parametrization/categories/pages/categories.ts` | 51 / 137 | Ramas de error, orden alternativo y estados de UI no ejercitados |
| `products/components/product-images-modal.component.ts` | 47 / 240 | Código sin UI (`previewItem`, `openPreview`, `retryUpload`, `updateItemStatus`) |
| `parametrization/units/pages/units.ts` | 47 / 137 | Ramas de error y unidades relacionadas |
| `parametrization/products/pages/products.ts` | 43 / 125 | Ramas de error y recargas combinadas |
| `parametrization/suppliers/pages/suppliers.ts` | 41 / 110 | Idem |
| `parametrization/warehouses/pages/warehouses.ts` | 38 / 110 | Idem |
| `products/components/product-form.component.ts` | 36 / 284 | Ramas de validación no disparadas |
| `suppliers/components/supplier-form.component.ts` | 21 / 187 | Validaciones secundarias |
| `auth/pages/register/register.ts` | 20 / 97 | Errores de red y ramas de registro no ejercitadas |

### Umbral

`angular.json` → configuración `coverage`:

```jsonc
"coverageThresholds": { "statements": 80, "branches": 75, "functions": 75, "lines": 85 }
```

Espeja la política de JaCoCo del backend (85% líneas / 75% ramas). Se ejecuta
con `pnpm test:coverage` y en `frontend-ci.yml`; el build local no se bloquea
por cobertura.

### JaCoCo vs v8

No son comparables 1:1: JaCoCo instrumenta bytecode y v8 instrumenta el JS
compilado. El umbral se fija con la misma **filosofía**, no con el mismo número
porque el backend ya está en 95.1/85.9.

## 4. Convenciones

- **Vitest 4** con globals activos (`describe`, `it`, `expect`, `vi`): no se
  importan.
- Spec co-locado: `foo.component.ts` → `foo.component.spec.ts`. `describe`
  con el nombre de la clase; nombres de test en español.
- **Nunca `any`** (`@typescript-eslint/no-explicit-any` es `error`) ni imports
  de tipo sin `import type` (`consistent-type-imports` es `error`).
  `pnpm build` corre ESLint antes del build, así que los specs también se lintean.
- Mockear **solo colaboradores externos**: `ApiService`, servicios de dominio,
  state services, `Router`/`ActivatedRoute`. Nunca la clase bajo prueba.
- Componentes: `TestBed.configureTestingModule({ imports: [Componente] })`,
  `fixture.componentRef.setInput(...)` para signal inputs, `detectChanges()` y
  aserciones por DOM/`aria-*`, no por clases Tailwind completas.
- Componentes con `<ng-template>` (modales): montar un host e insertar la vista
  embebida (`createEmbeddedView`) antes de asertar.
- Páginas smart: mockear el state service con signals reales (`signal`,
  `computed`) y `vi.fn()` para métodos; `Router`/`ActivatedRoute` con
  `mockRouterQuery()`. Para flush de `effect()` usar `TestBed.tick()`
  (`flushEffects` está deprecado).
- Formularios template-driven: `await fixture.whenStable()` antes de disparar
  eventos, porque `NgForm` registra los controles de forma asíncrona.
- Charts: `vi.mock('chart.js/auto')` + `stubCanvasContext()`; nunca asertar dibujo.
- Fixtures: usar las factories de `src/testing/fixtures.ts`; no duplicar
  literales de DTOs.
- No se testea código sin lógica: `core/models/**` (interfaces), `main.ts`,
  `app.config.ts` y `environments/**` quedan fuera del denominador.

### Helpers de `frontend/src/testing/`

| Archivo | Exporta |
|---|---|
| `fixtures.ts` | `ok`, `paged`, `pagedOk`, `problemDetail`, `validationProblem`, `appError`, `statusStats`, `product`, `productDetail`, `productStats`, `productImage`, `category`, `categoryDetail`, `unit`, `unitDetail`, `unitRelated`, `supplier`, `warehouse`, `inventorySummary`, `inventory`, `inventoryStats`, `movementSummary`, `movementDetail`, `movement` |
| `mocks.ts` | `mockApiService()`, `mockRouterQuery(params)` |
| `dom-stubs.ts` | `stubMatchMedia`, `stubResizeObserver`, `stubCreateObjectUrl`, `stubCanvasContext`, `stubScrollIntoView` |

## 5. Comandos

```bash
# Suite completa (una pasada)
cd frontend && pnpm test
make test-frontend

# Un archivo o carpeta (sin `--`)
pnpm test --include=src/app/core/services/product.service.spec.ts
pnpm test --include='src/app/features/**/state/*.spec.ts'

# Cobertura + umbral
pnpm test:coverage
make test-frontend-coverage

# Lint de specs concretos
pnpm exec eslint src/app/core/services/product.service.spec.ts
```

Reportes:

| Reporte | Ruta |
|---|---|
| HTML | `frontend/coverage/index.html` |
| Resumen JSON | `frontend/coverage/coverage-summary.json` |

## 5.1 E2E (Playwright)

Suite de humo contra el **backend real** para cubrir lo que los mocks no ven:
cookies `HttpOnly`, CSRF, CORS con credenciales, `ProblemDetail` y guards al
recargar. **No toca AWS/S3**: el flujo de imágenes queda fuera a propósito.

### Comandos

```bash
make e2e-up       # levanta PostgreSQL E2E en :5433 (persistente)
make e2e-reset    # borra el volumen y vuelve al seed
make test-e2e     # backend E2E en :8080 + Playwright (exige :8080 libre)
make e2e-down     # elimina contenedor y volumen E2E

cd frontend
pnpm e2e          # solo Playwright (backend ya arrancado)
pnpm e2e:ui       # modo interactivo
pnpm e2e:report   # abre el reporte HTML
```

### Aislamiento

| Pieza | Valor |
|---|---|
| Compose | `compose.e2e.yml`, proyecto `bodegatech-e2e` |
| PostgreSQL | `:5433`, base `bodegatech_e2e`, volumen `postgres_e2e_data` |
| Backend | Perfil `dev` con `DB_PORT=5433`, seed de Liquibase y ADMIN por bootstrap |
| Usuarios | `e2e-admin@bodegatech.local` y `e2e-operador@bodegatech.local` |
| Sesión | `storageState` (`admin.json` / `operator.json`) generado por API en el proyecto `setup` |
| Paralelismo | `workers: 1`; datos de escritura con sufijo único y teardown por API |

### Inventario

| Spec | Tests | Qué cubre |
|---|---:|---|
| `auth.spec.ts` | 4 | Login válido/inválido, `returnUrl`, logout |
| `navigation.spec.ts` | 3 | Sidebar por rol, sesión tras recarga, `/admin` y `/reports` denegados a OPERADOR |
| `dashboard.spec.ts` | 2 | KPIs, gráfico, actividad y recarga del resumen |
| `products-list.spec.ts` | 4 | Primera página, búsqueda, orden y paginación en URL |
| `product-edit.spec.ts` | 2 | Detalle fresco en el modal, SKU read-only y persistencia con toast |
| `inventory.spec.ts` | 2 | Filtro por bodega, stock bajo y modal de detalle |

Las credenciales y URLs se pueden sobreescribir con `E2E_ADMIN_EMAIL`,
`E2E_ADMIN_PASSWORD`, `E2E_OPERATOR_EMAIL`, `E2E_OPERATOR_PASSWORD`,
`E2E_API_URL` y `E2E_BASE_URL`.

### CI

`.github/workflows/frontend-e2e.yml` corre en **nightly (03:00 UTC)**,
`workflow_dispatch` y PRs con la label `run-e2e`. No bloquea PRs todavía; se
promoverá a check obligatorio cuando la suite mantenga <2% de fallos en ~20
ejecuciones.

## 6. Exclusiones de cobertura

Se excluyen solo archivos sin lógica propia: `main.ts`, `app.config.ts`,
`environments/**`, `*.spec.ts` y `*.d.ts`. Los modelos (`interfaces`) no
generan statements, así que no distorsionan la métrica. **No** se excluyen
páginas, state services ni componentes: son la parte que hay que medir.

## 7. Deuda conocida

Los tests documentan el comportamiento actual; los hallazgos siguientes **no**
se corrigieron en esta iteración.

### Correctitud (prioridad alta)

1. **`RichSelect` no filtra al buscar.** `searchQuery` es una propiedad plana y
   `filteredOptions` un `computed()`: el cómputo queda cacheado y nunca se
   invalida. Requiere `signal`.
2. **Los listados ignoran `size` de la URL.** Cargan con `state.pageSize()` (10)
   aunque la URL traiga `?size=25`, en contra de `docs/frontend/README.md`.
3. **`UnitRelatedTable.formatFactor()` destruye factores múltiplos de 10**
   (`1000 → "1"`, `10 → "1"`) por el `replace(/,?0+$/, '')`.
4. **`movement-items-form`: los errores por ítem nunca se pintan.**
   `validateItems()` devuelve copias y no actualiza `items`; además, editar la
   cantidad no re-emite `itemsChange`.
5. **`movement-register`: `itemsError()` no se renderiza** y `submitForm()`
   comprueba `itemsHasErrors` de forma síncrona mientras el hijo lo actualiza
   por `effect()` (posible carrera).
6. **`movements`: la columna Tipo declara `sortKey: 'type'`**, que no está en
   `MOVEMENT_SORT_FIELDS`; ordenar por esa columna escribe un `sort` inválido.
7. **Los state services no limpian el detalle al fallar.** Solo productos lo
   hace; units, categories, suppliers, warehouses, inventory y movements
   conservan el `selectedDetail` anterior si el `GET /{id}` falla.
8. **`ModalService.open(TemplateRef)` no resetea callbacks previos**: un
   `confirm()` posterior puede ejecutar el `onConfirm` de una apertura anterior.
9. **`ProductForm`/`UnitForm` no re-sincronizan si el input cambia** después
    de crear el componente: el `effect()` lee los valores dentro de
    `untracked()`. En el flujo real funciona porque el detalle se carga antes
    de abrir el modal.
10. **`unit-form`: `formIsBaseUnit` se ignora en modo crear** (default `true`).
11. **`product-form`: en edición solo el SKU es read-only**; stock mínimo y
    máximo siguen editables.
12. **El carrito del registro de movimientos vive en el componente**, no en
    `MovementRegisterStateService`; `loadFormOptions` usa un flag compartido
    que puede quedar en `true` si falla una dependencia.

### Accesibilidad

1. `rich-select` no expone `role="listbox"/"option"` ni navegación con
   flechas/Enter; solo `Escape`.
2. `toggle-switch` no tiene `role="switch"` ni `aria-checked` (solo el
   checkbox nativo `sr-only`).
3. El backdrop del modal cierra aunque `isLoading()` sea `true`, mientras el
   botón Cancelar sí está deshabilitado.

### Calidad y contratos

1. `data-table`: `formatter` se ignora si la columna no declara `type`;
   `BtCellDirective` no se re-exporta desde `DataTable`; la paginación no
   trunca números de página.
2. `ProductImagesModal` tiene código sin UI: `updateItemStatus()`,
   `previewItem`/`openPreview()`, `retryUpload()`.
3. `ToastService` no cancela los `setTimeout` al hacer `dismiss()`/`clear()`.
4. Los modales delete no emiten id: dependen de `ModalService`.
5. `ProductEditModal` declara inputs que su template no usa.
6. `allowSignalWrites` está deprecado y emite warnings.
7. Las rutas no definen `title`.
8. `ProductImageService.uploadToS3` envía `Content-Type` que el presign del
   backend no firma: funciona con S3, pero no se valida el tipo.

### Cobertura pendiente

1. `features/pages` está en 74.1%: faltan ramas de error y combinaciones de
   orden/filtro en los cinco listados.
2. `product-images-modal` (50/250) y `product-form` (36/284) concentran el
   resto.

## 8. Mantenimiento de este documento

Actualizar cuando:

- Se añade o elimina una suite → sección 2 e inventario de la sección 1.
- Cambia el número de tests → totales de la sección 1.
- Cambia la cobertura o el umbral → sección 3.
- Cambia una convención o un comando → secciones 4 y 5.
- Se corrige un punto de la deuda → quitarlo de la sección 7.
- Cambia la fecha de la cabecera.

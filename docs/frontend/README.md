# Frontend — BodegaTech UI

> [← Documentación](../README.md) · [Backend](../backend/README.md) · [Operaciones](../operations/deployment.md)

> ⚠️ **OBLIGATORIO:** Cargar la(s) skill(s) correspondiente(s) ANTES de escribir cualquier código frontend,
> incluyendo bugs, refactoring, features nuevas y mejoras. Ver tabla abajo.

## Skills disponibles — Cuándo cargar cada una

**OBLIGATORIO:** Leer esta sección y cargar la(s) skill(s) apropiada(s) según la tarea específica.

### Por tipo de tarea

| Tarea | Skills a cargar | Descripción | Keywords |
|-------|-----------------|-------------|----------|
| **Componentes / páginas** | `angular-developer`, `frontend-design` | Componentes standalone, signals, change detection, y estilos Tailwind | `input()`, `output()`, `OnPush`, componentes nuevos |
| **State management / signals** | `angular-developer` | Estado reactivo con signal(), computed(), linkedSignal(), effects | `signal()`, `effect()`, `computed()`, `linkedSignal()`, `untracked()` |
| **Formularios / modales** | `angular-developer` | Signal Forms API (v21+), validación, forms en modales | `ngModel`, `submitTrigger`, validación, campos touched, modales |
| **HTTP / API calls** | `angular-developer` | resource(), httpResource(), HttpClient, request/response, interceptors | `resource()`, `httpResource()`, API calls, interceptors |
| **Routing / navegación** | `angular-developer` | Route config, lazy loading, guards funcionales, parámetros de ruta | routing, guards, lazy loading, parámetros de ruta |
| **Servicios / DI** | `angular-developer` | inject(), injection tokens, providers, jerarquía de DI | `inject()`, injection tokens, providers, DI |
| **Directivas custom** | `angular-developer` | Attribute directives, structural directives, host directives | directivas custom, attribute directives, structural directives |
| **Tests unitarios** | `angular-developer` | Vitest/Jasmine, TestBed, signals, mocking, componentes con OnPush | tests, Vitest, Jasmine, TestBed, mocking |
| **Build / CLI / optimización** | `angular-developer` | Angular CLI, generación de código, builds, testing, optimización | CLI, build, optimización, code generation |
| **UI / layouts / diseño** | `frontend-design` | Componentes visuales, páginas, diseño distintivo | UI, layouts, diseño, estilos visuales |
| **Calidad visual / jerarquía** | `refactoring-ui` | Jerarquía, spacing, tipografía, sombras, contraste; "se ve amateur" | jerarquía, spacing, tipografía, sombras, se ve amateur |
| **Estados y feedback** | `microinteractions` | Trigger → rules → feedback → loops; skeleton, loading, botones async, toasts | microinteracción, loading, feedback, skeleton, estados |
| **Motion / animaciones** | `motion-system` | Tokens de duración/easing, coreografía, `prefers-reduced-motion` | animación, duración, easing, reduced motion, transiciones |
| **Tailwind CSS v4** | `tailwind-css-patterns` | Utilities, responsive, dark mode, patrones de layout y componentes | Tailwind, utilities, responsive, dark mode |
| **Accesibilidad** | `accessibility` | WCAG 2.2, teclado, screen readers, contraste | accesibilidad, a11y, WCAG, teclado |

> ℹ️ Las skills `angular-*` de `analogjs` están **deprecadas** y fueron reemplazadas por la skill oficial
> `angular-developer` de `angular/skills`, que cubre componentes, signals, forms, HTTP, routing, DI,
> directivas, testing, CLI y SSR en un solo paquete. No instalar las de `analogjs`.

### Cuando en duda

- **Nueva feature de UI:** carga `angular-developer` + `frontend-design`
- **Nueva página o rediseño:** carga además `refactoring-ui` (jerarquía y spacing)
- **Loading, feedback o microinteracciones:** carga `microinteractions` (+ `motion-system` si hay animación)
- **Bug o refactoring:** carga `angular-developer` + la(s) que corresponda(n) al área específica
- **Backend + Frontend:** carga `java-springboot`, `postgresql-optimization` para backend, luego llama los skills frontend según la UI
- **Infra:** `docker-compose-patterns` para Compose y `terraform-engineer` para Terraform/AWS

## Stack verificado

- Angular **21.2** (standalone components) — el `package.json` dice `^21.2.0`
- Tailwind CSS v4 — usa valores arbitrarios, no clases de contenedor estándar
- pnpm 10.30.3
- TypeScript 5.9

## Configuración runtime (`config.json`)

- `RuntimeConfigService` (`core/config/`) carga `config.json`, servido junto a `index.html`, en un
  `provideAppInitializer` **antes** de restaurar la sesión.
- Campos: `apiUrl` (string no vacío) y `registrationEnabled` (boolean). Valores vacíos, `null` o de
  tipo incorrecto se ignoran y se conservan los de `environment.ts` / `environment.prod.ts`.
- `ApiService`, `authInterceptor`, `login` y `register` leen del servicio; no importan `environment`.
- En despliegue el archivo se genera desde variables de entorno:
  `API_URL=... REGISTRATION_ENABLED=false ./scripts/frontend-config.sh` (o `make config-frontend`).
  Ver [`operations/deployment.md`](../operations/deployment.md) y ADR-0016.

## Comandos esenciales

```bash
cd frontend   # ⚠️ SIEMPRE desde esta carpeta

pnpm start          # servidor de desarrollo
pnpm build          # lint + build producción (ng lint && ng build)
pnpm lint           # ESLint
pnpm lint:fix       # ESLint con auto-fix
pnpm test           # tests unitarios
pnpm ng generate component features/mi-feature/pages/mi-pagina --standalone --skip-tests
pnpm ng generate service core/services/mi-servicio
```

## Reglas críticas de Tailwind v4

⚠️ **NO usar** `max-w-md`, `w-sm`, `h-lg`, etc. — Tailwind v4 las interpreta como variables CSS `--spacing-*` (píxeles mínimos), no como tamaños de contenedor.

**Siempre usar valores arbitrarios explícitos:**
```html
max-w-[32rem]   w-[24rem]   max-h-[30rem]
```
Aplica a: `w-*`, `h-*`, `max-w-*`, `max-h-*`, `min-w-*`, `min-h-*`.

**Tamaños de modal definidos en el proyecto:**
| size | clase aplicada |
|------|---------------|
| `'sm'` | `max-w-[20rem]` |
| `'md'` | `max-w-[28rem]` |
| `'lg'` | `max-w-[32rem]` |
| `'xl'` | `max-w-[36rem]` |
| `'2xl'` | `max-w-[42rem]` |

## Motion — tokens y reduced motion

Definidos en `src/tailwind.css`. **No inventar duraciones ni easings por componente.**

| Token | Valor | Uso |
|-------|-------|-----|
| `--duration-instant` | 50ms | Cambios de estado inmediatos (toggle, check) |
| `--duration-fast` | 100ms | Tooltips, chips, feedback pequeño |
| `--duration-normal` | 200ms | Default: hover, focus, color |
| `--duration-moderate` | 300ms | Modales, paneles |
| `--duration-slow` | 400ms | Transiciones de página |

- Easings: `--ease-standard`, `--ease-decelerate`, `--ease-accelerate` → utilities `ease-standard`, etc.
- Utilities de duración: `duration-instant`, `duration-fast`, `duration-normal`, `duration-moderate`, `duration-slow`.
- Animaciones listas: `animate-fade-in`, `animate-modal-in`.
- `prefers-reduced-motion` se resuelve **global**: las duraciones colapsan a 1ms y las entradas
  decorativas solo hacen fade. Los spinners se conservan (informan estado esencial).

## Convenciones de código

- Selector de todos los componentes: prefijo `bt-` (ej: `bt-modal`, `bt-data-table`)
- Archivos en kebab-case: `unit-form.component.ts`, `unit-state.service.ts`
- `pages/` y `layout/` → siempre 3 archivos (`.ts` + `.html` + `.scss`)
- `components/` internos de un feature → single-file si < ~150 líneas combinadas
- Sin `NgModule` — todo standalone
- Signals para estado: `signal()`, `computed()`, `effect()`; NO `BehaviorSubject` ni `Observable` de estado
- `FormsModule` + `[(ngModel)]` con signals locales para formularios en modales (no Reactive Forms)
- Minimizar comentarios — el código debe ser auto-documentado

## Autenticación en la SPA

- `core/auth/auth.service.ts` mantiene el usuario en signals; no guarda tokens en
  `localStorage`.
- `provideAppInitializer` llama a `GET /api/auth/me` para hidratar la sesión antes de
  arrancar el router.
- `authGuard` protege el layout y redirige a `/login?returnUrl=...` si no hay sesión;
  `guestGuard` evita que un usuario autenticado vuelva a login/registro.
- `authInterceptor` añade `withCredentials` y `X-XSRF-TOKEN` solo a la URL de la API resuelta en
  runtime (`RuntimeConfigService`), nunca al PUT directo a S3, y gestiona el `401` global.
- `/login` y `/register` están fuera de `MainLayout`; el resto de rutas exigen sesión.
- El topbar usa `bt-user-menu` (avatar + nombre + chevron) con `Mi perfil` y `Cerrar sesión`;
  no reutiliza `bt-dropdown-menu`, que es para filtros y orden.
- `/profile` permite editar el nombre y cambiar la contraseña con la actual; email y roles son
  de solo lectura. El cambio conserva la sesión y cierra las demás.
- El sidebar no tiene pie de navegación: se retiraron `Soporte` y `Configuración` porque no
  existían sus rutas y el wildcard los devolvía al dashboard. Si se recuperan, deben traer su
  ruta y su página; no se añaden enlaces sin destino.
- `/admin` exige `roleGuard` con `data.roles: ['ADMIN']`; `/reports` exige
  `['ADMIN','SUPERVISOR','CONSULTOR']` y `/inventory/movements-register` exige
  `['ADMIN','SUPERVISOR','OPERADOR']`. El sidebar oculta las entradas sin permiso.
- `core/auth/permissions.ts` define la matriz rol → permiso (`products:write`,
  `products:delete`, `suppliers:write`, `movements:adjust`, `reports:read`, `costs:read`,
  `users:manage`, etc.). Las páginas usan `AuthService.can(permission)` para ocultar
  botones, columnas de acciones y CTAs de estado vacío. El backend vuelve a validar.
- `OPERADOR` no ve el valor del inventario ni el precio de costo; el backend omite esos
  campos y la UI también oculta la tarjeta y la fila.
- La gestión de usuarios vive en `features/admin/users/`: tabla con estado/roles/búsqueda,
  crear, editar, activar/desactivar y eliminar lógicamente. No hay reset administrativo de
  contraseña.
- Los roles se muestran con `USER_ROLE_OPTIONS` (`ADMIN` = Administrador,
  `SUPERVISOR` = Supervisor, `OPERADOR` = Bodeguero / Operador,
  `CONSULTOR` = Consulta / Auditoría); no usar los antiguos `Admin/Editor/Viewer` de la
  maqueta.

## Estado de tabla en la URL

Las tablas guardan página, filtros y orden en query params para que F5 y los enlaces compartidos restauren el listado.
Contrato (Productos como referencia):

| Param | Valores | Default (se omite) |
|-------|---------|--------------------|
| `page` | entero ≥ 1 | `1` |
| `status` | `active` \| `inactive` | `all` |
| `sort` | `createdAt` \| `name` \| `salePrice` | `createdAt` |
| `dir` | `asc` \| `desc` | `desc` |
| `q` | texto de búsqueda | vacío |

Reglas:

- La URL es la fuente de verdad: `toSignal(route.queryParamMap)` + `computed` + `effect` con `untracked`.
- Los handlers navegan con `updateTableQueryParams` (`merge`, `replaceUrl: true`); no llaman al state directamente.
- Cambiar filtro u orden resetea `page`.
- Los nombres de UI se traducen a la API en `core/utils/query-params.utils.ts` (`status` → `isActive`).
- Los parámetros con valor por defecto no se escriben en la URL.
- Inventario usa además `warehouse` y `lowStock`; Movimientos solo `page`, `sort` y `dir`.
- Los listados con filtro de estado exponen `GET /api/{recurso}/stats` con conteos para los tabs.

### Patrón obligatorio de tablas

Toda tabla nueva (listado paginado con filtros) debe seguir este patrón.

| Pieza | Componente / archivo | Uso |
|-------|----------------------|-----|
| Segmented control | `shared/components/segmented-control` | Filtros exclusivos con icono y contador (`Todos`, `Activos`, `Inactivos`) |
| Menú de orden | `shared/components/dropdown-menu` | `sort`/`dir` accesible (`role="menu"`); **no** usar `<select>` nativo. El trigger muestra el orden activo (`sortLabel`), no un label fijo |
| Encabezados ordenables | `bt-data-table` + `DataTableColumn.sortKey` | Clic alterna `asc -> desc -> sin orden` (vuelve al default); usar `[sortField]`, `[sortDirection]` y `(sortChange)` |
| Búsqueda | `shared/components/search-input` | `q` en la URL, `[debounceMs]="300"` y chip con `×` |
| Chips de filtros activos | markup en la página | Chip con `×` para quitar el filtro, sin enlace “Limpiar filtros” |
| Toolbar | tarjeta bajo el header | Solo filtros, búsqueda y orden; sin acciones de página |
| Header | `bt-page-header [compact]="true"` | Título + refrescar + acción primaria, envueltas en `div.flex` con `gap-2` |
| Fechas | `core/utils/date.utils.ts` | Relativas (`Hoy`, `Ayer`) con `title` absoluto |
| Query params | `core/utils/query-params.utils.ts` | `parsePage`, `parseStatus`, `parseSortField`, `parseSortDirection`, `parseBooleanParam`, `statusToIsActive`, `updateTableQueryParams` |

Estructura canónica:

```
bt-page-header [compact]            -> título + refrescar + acción primaria
tarjeta toolbar                     -> segmented control + búsqueda + orden
chips (solo si hay filtros)         -> filtro activo ×
bt-data-table                       -> tabla + paginación
```

Checklist frontend para un módulo nuevo:

- [ ] Estado en la URL: `page`, filtros, `sort` y `dir`; defaults omitidos.
- [ ] `toSignal(route.queryParamMap)` + `computed`; un solo `effect` carga con `untracked`.
- [ ] Los handlers navegan con `updateTableQueryParams` (`merge`, `replaceUrl: true`), no llaman al state.
- [ ] Cambiar filtro u orden resetea `page`.
- [ ] `getCurrentPageForDataTable()` devuelve la página de la URL.
- [ ] Tabs con conteos desde `GET /api/{recurso}/stats` y recarga tras crear/editar/eliminar.
- [ ] Columnas ordenables con `sortKey`, `[sortField]`, `[sortDirection]` y `(sortChange)`; tercer clic limpia el orden.
- [ ] El trigger de orden muestra el label activo (`sortLabel`).
- [ ] Chips y estado vacío contextual (“No hay … activos” + “Ver todos”).
- [ ] Header con `[compact]="true"` y acciones de página (refrescar + primaria) solo en el header.

## Patrón Smart/Dumb (componentización)

**Cuándo extraer sub-componentes:**
- HTML de página > 300 líneas
- TS > 250 líneas con validadores + efectos entrelazados
- Múltiples `ng-template` de modales inline

**Estructura de un feature componentizado:**
```
features/{modulo}/
├── components/
│   ├── {entity}-form.component.ts       ← formulario compartido create+edit
│   ├── {entity}-create-modal.component.ts
│   ├── {entity}-edit-modal.component.ts
│   ├── {entity}-delete-modal.component.ts
│   └── {entity}-related-table.component.ts
├── pages/{entity}/
│   ├── {entity}.ts    ← solo coordinación (~150 líneas)
│   ├── {entity}.html  ← solo layout + DataTable (~80 líneas)
│   └── {entity}.scss
└── state/
    └── {entity}-state.service.ts
```

**Regla Smart/Dumb:**
- La página (smart): único que inyecta `StateService`, coordina efectos y abre modales.
- Componentes hijos (dumb): solo `input()` y `output()`, validan localmente con `computed()`, NO inyectan `StateService`.

**Patrón TemplateRef para modales:**
Los componentes modal exponen `templateRef` via `@ViewChild('templateXxx') templateRef!: TemplateRef<unknown>` y el componente modal tiene `:host { display: none; }`. La página lee `modalComponent.templateRef` y lo pasa a `modalService.open()`.

**Patrón formulario reutilizable:**
- Signals locales para `ngModel` (`formNameLocal = signal('')`)
- `effect()` en constructor sincroniza inputs externos → signals locales
- Métodos públicos: `markAllTouched()`, `hasErrors` (computed), `getFormValues()`
- La página llama estos métodos via `@ViewChild(FormComponent) form!`

Referencia canónica: `features/parametrization/units/`

## State Service — patrón de signals

```typescript
// Privado (escribible)
private _items = signal<ItemDto[]>([]);
private _operationSuccess = signal(0);

// Público (readonly)
readonly items = this._items.asReadonly();
readonly operationSuccess = this._operationSuccess.asReadonly();
```

Al completarse una operación exitosa: `this._operationSuccess.update(v => v + 1)`.  
Los componentes reaccionan con `effect(() => { if (this.state.operationSuccess() > 0) ... })`.

### Manejo de HTTP en state services

**Siempre usar `subscribe({ next, error })`** — nunca `pipe(catchError(...)).subscribe()`.

El patrón incorrecto hace que el callback se ejecute también en errores (porque `catchError` retorna `of(null)`), disparando `operationSuccess` y mutando estado aunque la operación haya fallado.

Para errores 400 con validación de campos: chequear `error.status === 400 && error.fieldErrors` en el bloque `error:`.

## Modal de edición — datos frescos

Al abrir una modal de edición, NO usar datos del listado (stale). Siempre llamar `state.loadById(id)` que hace `GET /api/{recurso}/{id}` y popula `selectedDetail`.

El state service necesita:
- `_selectedDetail = signal<Detail | null>(null)`
- `_isLoadingDetail = signal(false)`
- `clearErrors()` debe resetear `_selectedDetail` a `null`

La modal muestra spinner mientras `isLoadingDetail()` es true. El `ModalService.open()` recibe `isLoading: () => this.state.isLoadingDetail()` para deshabilitar el botón de confirmar.

## Campos read-only en modales

Usar `<input type="text" [value]="valor" readonly>` con clases:
```
bg-surface-container border border-outline-variant rounded-lg px-3 py-2 text-sm cursor-not-allowed opacity-75
```
No usar `<p>` simple — el texto se pierde visualmente sin estructura de campo.

## Estilos estándar de formularios

**Todos los inputs, selects y textareas deben seguir este patrón canónico:**

### Label + campo obligatorio
```html
<label class="block text-sm font-medium text-on-surface mb-1">
  Campo <span class="text-error">*</span>
</label>
```

### Input / Textarea (estado normal)
```html
<input 
  type="text"
  class="w-full px-3 py-2 border border-outline-variant rounded-lg bg-surface text-on-surface
         placeholder:text-on-surface-variant text-sm
         focus:outline-none focus:border-primary focus:ring-2 focus:ring-primary/20 transition-colors"
  placeholder="Ej: Mi valor" />
```

### Select (estado normal)
```html
<select
  class="w-full px-3 py-2 border border-outline-variant rounded-lg bg-surface text-on-surface text-sm
         focus:outline-none focus:border-primary focus:ring-2 focus:ring-primary/20 transition-colors">
  <option value="">-- Seleccionar --</option>
</select>
```

### Clases de error (aplicar cuando hay errores)
```html
[class.border-error]="hasError"
[class.focus:ring-error/20]="hasError"
```

### Mensaje de error
```html
<p class="text-xs text-error mt-1">Mensaje de error del backend o validación</p>
```

### Input read-only (para edición, SKU, stock, etc.)
```html
<input
  type="text"
  [value]="valor"
  readonly
  class="w-full px-3 py-2 border border-outline-variant rounded-lg bg-surface-container text-on-surface text-sm
         cursor-not-allowed opacity-75" />
```

### Componentes de ejemplo estandarizados
- **Categorías** (`features/parametrization/categories/pages/categories/categories.html`) ✅ Correcto
- **Unidades** (`features/parametrization/units/components/unit-form.component.ts`) ✅ Correcto
- **Productos** (`features/parametrization/products/components/product-form.component.ts`) — debe ajustarse al estándar

---

## Feedback asíncrono — `bt-button` y `bt-skeleton`

### `bt-button`

Usar siempre `bt-button` para acciones; no repetir `bg-primary ... rounded-lg` a mano.

```html
<bt-button icon="add" (click)="openCreateModal()">Nueva Unidad</bt-button>
<bt-button variant="secondary" icon="refresh" (click)="refresh()">Refrescar</bt-button>
<bt-button type="submit" [loading]="isSaving()" loadingLabel="Guardando...">Guardar</bt-button>
```

- `variant`: `primary` (default) · `secondary` · `ghost` · `danger` · `link`
- `size`: `sm` · `md` (default) · `lg`
- `loading`: bloquea el botón, expone `aria-busy="true"` y muestra spinner
- `loadingLabel`: reemplaza el contenido mientras carga ("Guardando...")
- `icon`: nombre de Material Symbols; `minWidth`: evita saltos al aparecer el spinner

### `bt-skeleton`

```html
<bt-skeleton variant="text" [lines]="3" />
<bt-skeleton variant="block" height="5rem" />
<bt-skeleton variant="circle" width="2.5rem" height="2.5rem" />
```

`variant`: `text` · `block` · `circle`. `animation`: `shimmer` (default) · `pulse` · `none`.
Es decorativo (`aria-hidden`): el contenedor anuncia la carga con `aria-busy` y texto `sr-only`.

### Regla de carga en listados

`bt-data-table` ya renderiza filas skeleton con `[loading]="true"`.
**No** envolver la tabla en `@if (state.isLoading())` con un spinner: rompe el skeleton
y produce salto de layout. Renderizar siempre la tabla:

```html
@if (state.isEmpty()) {
  <!-- empty state -->
} @else {
  <bt-data-table [data]="state.items()" [loading]="state.isLoading()" ... />
}
```

### Bloqueo de acciones async

Todo state service que crea/actualiza expone `isSaving` (guardado contra doble submit
con `if (this._isSaving()) return`). Las páginas lo pasan al modal:

```ts
isLoading: () => this.state.isSaving() || this.state.isLoadingDetail(),  // editar
isLoading: () => this.state.isSaving(),                                  // crear
isLoading: () => this.state.isDeleting(),                                // eliminar
```

`ModalService` deshabilita Confirmar/Cancelar y muestra "Procesando..." mientras
`isLoading()` sea true.

## Toast Notifications

```typescript
// inyectar ToastService
toastService.success(message, duration?);  // 4s default
toastService.error(message, duration?);    // 5s default
toastService.warning(message);
toastService.info(message);
```

Integración CRUD estándar:
1. `pendingAction = signal<'create'|'edit'|'delete'|null>(null)` en el componente página
2. Setear antes de llamar al state: `this.pendingAction.set('create')`
3. En el effect de `operationSuccess`: lanzar toast con mensaje según `pendingAction()`

## Constantes y enums (`core/constants/`)

Por cada enum del backend, crear un archivo `{entity}-{field}.constants.ts` que exporte:
- El enum TypeScript
- Interfaz `{Name}Option { value, label }`
- Array `{NAME}_OPTIONS` para iterar en selects
- Función `get{Name}Label(value): string`

Referencia: `core/constants/unit-type.constants.ts`

## `<bt-modal>` y `<bt-toast>` — ubicación crítica

Deben estar en `main-layout.html` **fuera del `<router-outlet>`** para evitar quedar atrapados por `overflow-hidden` o `transform` de ancestros.

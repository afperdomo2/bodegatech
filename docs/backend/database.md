# 🗄 Modelo de datos — BodegaTech

> [← Documentación](../README.md) · [Backend](README.md)

Cómo está modelada la información: entidades, relaciones, restricciones e invariantes. El DDL
real vive en [`db/changelog/`](../../src/main/resources/db/changelog/) y **es la fuente de verdad**;
este documento explica el *porqué* del modelo y qué se rompe si se cambia sin cuidado.

---

## 📑 Contenido

1. [🧭 Alcance y fuentes](#-alcance-y-fuentes)
2. [🗺 Vista por dominios](#-vista-por-dominios)
3. [🧩 Modelo entidad-relación](#-modelo-entidad-relación)
4. [📋 Catálogo de tablas](#-catálogo-de-tablas)
5. [🔗 Matriz de relaciones](#-matriz-de-relaciones)
6. [🏷 Enumeraciones y estados](#-enumeraciones-y-estados)
7. [🧮 Reglas de integridad y negocio](#-reglas-de-integridad-y-negocio)
8. [⚡ Índices](#-índices)
9. [🗄 Historial de migraciones](#-historial-de-migraciones)
10. [⚠ Deudas y riesgos](#-deudas-y-riesgos)
11. [➕ Cómo cambiar el modelo](#-cómo-cambiar-el-modelo)
12. [📚 Documentos relacionados](#-documentos-relacionados)

---

## 🧭 Alcance y fuentes

| Fuente | Qué manda |
|--------|-----------|
| `src/main/resources/db/changelog/V*.sql` | Estructura real de tablas, constraints e índices |
| Entidades JPA en `module/*/entity/` | Mapeo objeto-relacional y nombres de columna |
| `ddl-auto: validate` | Cualquier divergencia entidad ↔ BD impide arrancar |
| Este documento | Semántica, relaciones, reglas y deudas |

**Principios del modelo**

- **PostgreSQL es la única fuente de verdad.** S3 guarda binarios; la BD guarda las claves
  (`file_key`, `thumbnail_key`, `medium_key`).
- **Toda tabla auditada** comparte `id` UUID, `created_at`, `updated_at` y `version`
  (optimistic locking). La única excepción es `product_images`, que solo tiene `created_at`.
- **Los enums se guardan como texto** (`@Enumerated(EnumType.STRING)`), no como ordinal: el
  valor sobrevive a reordenamientos del enum.
- **Los importes y cantidades son `NUMERIC(19, 4)`**, no `float`. Los factores de conversión,
  `NUMERIC(19, 10)`.

---

## 🗺 Vista por dominios

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="../images/database-domains-dark.png">
  <img alt="Vista por dominios: catálogo con categories, measurement_units, suppliers, products y product_images; stock con warehouses e inventories; movimientos con inventory_movements y movement_details" src="../images/database-domains.png">
</picture>

- **Catálogo**: datos maestros (categorías, unidades, proveedores, productos e imágenes).
- **Stock**: existencias por combinación producto × bodega; una fila por par.
- **Movimientos**: cabecera del documento + líneas con el snapshot del stock antes/después.

> Esta vista cubre los dominios de inventario. Usuarios, remember-me e idempotencia se detallan
> en el ER y en el catálogo de tablas.

---

## 🧩 Modelo entidad-relación

Cardinalidades en notación `1:N` (uno a muchos) y `0..1:N` (opcional a muchos). Las columnas
concretas están en el [catálogo de tablas](#-catálogo-de-tablas).

```mermaid
erDiagram
    CATEGORIES ||--o{ PRODUCTS : clasifica
    MEASUREMENT_UNITS ||--o{ PRODUCTS : unidad
    MEASUREMENT_UNITS |o--o{ MEASUREMENT_UNITS : base
    SUPPLIERS |o--o{ PRODUCTS : provee
    PRODUCTS ||--o{ PRODUCT_IMAGES : imagenes
    PRODUCTS ||--o{ INVENTORIES : stock
    WAREHOUSES ||--o{ INVENTORIES : deposito
    WAREHOUSES ||--o{ INVENTORY_MOVEMENTS : registra
    SUPPLIERS |o--o{ INVENTORY_MOVEMENTS : provee
    INVENTORY_MOVEMENTS ||--o{ MOVEMENT_DETAILS : lineas
    PRODUCTS ||--o{ MOVEMENT_DETAILS : detalle
    USERS ||--o{ USER_ROLES : roles
    USERS ||--o{ IDEMPOTENCY_KEYS : claves
    PERSISTENT_LOGINS {
        varchar series PK
        varchar username
    }
```

> El diagrama vive en Markdown (Mermaid) para actualizarlo en el mismo PR que el esquema. Si tu
> visor no renderiza Mermaid, el catálogo de tablas y la matriz de relaciones son la referencia
> equivalente.

Lectura rápida:

- Un producto **siempre** tiene categoría y unidad; el proveedor es opcional.
- Un producto puede tener **muchas** imágenes, pero solo una marcada `is_main`.
- Un producto no se repite por bodega: `(product_id, warehouse_id)` es único.
- Un movimiento pertenece a **una** bodega y tiene **una o más** líneas.
- Las unidades son jerárquicas: una unidad derivada apunta a su unidad base del mismo tipo.
- Un usuario tiene uno o varios roles; `persistent_logins` guarda el remember-me por `username`
  (sin FK, la gestiona Spring Security).
- `idempotency_keys` referencia al usuario que hizo el POST y caduca por `expires_at`.

---

## 📋 Catálogo de tablas

### 🏷 Catálogo

| Tabla | Columnas relevantes | Restricciones |
|-------|--------------------|---------------|
| `categories` | `name`, `description`, `is_active` | `name` UNIQUE; índice por `is_active` |
| `measurement_units` | `name`, `abbreviation`, `type`, `is_base_unit`, `base_unit_id`, `conversion_factor`, `is_active` | `name` y `abbreviation` UNIQUE; auto-referencia `base_unit_id` con **ON DELETE SET NULL** |
| `suppliers` | `name`, `nit`, `contact_name`, `email`, `phone`, `address`, `is_active` | `nit` UNIQUE; todos los campos de contacto son `NOT NULL` |
| `products` | `name`, `sku`, `barcode`, `sale_price`, `cost_price`, `min_stock`, `max_stock`, `category_id`, `unit_id`, `supplier_id`, `main_image_key`, `is_active` | `sku` y `barcode` UNIQUE; `category_id`/`unit_id` `NOT NULL`; `supplier_id` opcional |
| `product_images` | `file_key`, `thumbnail_key`, `medium_key`, `is_main`, `status`, `product_id`, `created_at` | FK a producto con **ON DELETE CASCADE**; **sin** `updated_at` ni `version` |
| `users` | `name`, `email`, `password_hash`, `is_active`, `last_login_at`, `deleted_at` | `email` UNIQUE; soft delete con `deleted_at`; `is_active` para desactivación rápida |
| `user_roles` | `user_id`, `role` | PK `(user_id, role)`; FK a `users` con **ON DELETE CASCADE**; `role` en (`ADMIN`, `SUPERVISOR`, `OPERADOR`, `CONSULTOR`) |

### 📦 Stock

| Tabla | Columnas relevantes | Restricciones |
|-------|--------------------|---------------|
| `warehouses` | `name`, `code`, `location`, `description`, `is_active` | `code` UNIQUE; `location` opcional, `description` obligatoria |
| `inventories` | `product_id`, `warehouse_id`, `quantity`, `reserved_quantity`, `last_movement_at` | UNIQUE `(product_id, warehouse_id)`; ambas FK con **ON DELETE CASCADE**; cantidades `NOT NULL DEFAULT 0` |

### 📥 Movimientos

| Tabla | Columnas relevantes | Restricciones |
|-------|--------------------|---------------|
| `inventory_movements` | `type`, `warehouse_id`, `supplier_id`, `reference_document`, `observations` | `warehouse_id` obligatorio (sin cascade); `supplier_id` opcional con **SET NULL** |
| `movement_details` | `movement_id`, `product_id`, `quantity`, `previous_stock`, `current_stock` | FK al movimiento con **ON DELETE CASCADE**; FK a producto **sin** cascade; sin UNIQUE `(movement_id, product_id)` |

### 🔁 Infraestructura

| Tabla | Columnas relevantes | Restricciones |
|-------|--------------------|---------------|
| `idempotency_keys` | `user_id`, `method`, `path`, `idempotency_key`, `request_hash`, `status`, `response_code`, `response_body`, `created_at`, `expires_at` | PK `(user_id, method, path, idempotency_key)`; FK a `users` con **ON DELETE CASCADE**; `status` en (`PROCESSING`, `COMPLETED`, `FAILED`); `response_body` JSONB; índice por `expires_at` |
| `persistent_logins` | `username`, `series`, `token`, `last_used` | PK `series`; índice por `username`; **sin FK** a `users` (Spring Security la relaciona por `username`) |

> **Convención de auditoría:** todas las tablas anteriores llevan `created_at`, `updated_at` y
> `version`, salvo `product_images` (solo `created_at`), `idempotency_keys` (solo `created_at` y
> `expires_at`: estado efímero de infraestructura) y `persistent_logins` (sin auditoría: la
> gestiona Spring Security).

---

## 🔗 Matriz de relaciones

| Origen | Destino | Campo | Cardinalidad | Nulo | ON DELETE |
|--------|---------|-------|--------------|------|-----------|
| `measurement_units` | `measurement_units` | `base_unit_id` | 0..1 → 0..* | sí | `SET NULL` |
| `product_images` | `products` | `product_id` | * → 1 | no | `CASCADE` |
| `products` | `categories` | `category_id` | * → 1 | no | `RESTRICT` |
| `products` | `measurement_units` | `unit_id` | * → 1 | no | `RESTRICT` |
| `products` | `suppliers` | `supplier_id` | * → 0..1 | sí | `SET NULL` |
| `inventories` | `products` | `product_id` | * → 1 | no | `CASCADE` |
| `inventories` | `warehouses` | `warehouse_id` | * → 1 | no | `CASCADE` |
| `inventory_movements` | `warehouses` | `warehouse_id` | * → 1 | no | `RESTRICT` |
| `inventory_movements` | `suppliers` | `supplier_id` | * → 0..1 | sí | `SET NULL` |
| `movement_details` | `inventory_movements` | `movement_id` | * → 1 | no | `CASCADE` |
| `movement_details` | `products` | `product_id` | * → 1 | no | `RESTRICT` |
| `user_roles` | `users` | `user_id` | * → 1 | no | `CASCADE` |
| `idempotency_keys` | `users` | `user_id` | * → 1 | no | `CASCADE` |

`RESTRICT` en el DDL equivale a **no declarar** `ON DELETE`: PostgreSQL rechaza el borrado del
padre mientras existan hijos. `persistent_logins` no tiene FK: Spring Security la relaciona con
`users` por `username`.

---

## 🏷 Enumeraciones y estados

| Enum | Valores | Uso |
|------|---------|-----|
| `UnitType` | `MASS`, `VOLUME`, `LENGTH`, `AREA`, `QUANTITY`, `TIME`, `TEMPERATURE` | Tipo de `measurement_units`; una unidad derivada debe compartir el tipo de su base |
| `MovementType` | `PURCHASE_ENTRY`, `SALE_EXIT`, `TRANSFER_ENTRY`, `TRANSFER_EXIT`, `ADJUSTMENT_POS`, `ADJUSTMENT_NEG` | Define si el movimiento suma o resta stock |
| `ImageStatus` | `PROCESSING`, `READY`, `FAILED` | Ciclo de vida del procesamiento en Lambda |
| `UserRole` | `ADMIN`, `SUPERVISOR`, `OPERADOR`, `CONSULTOR` | Roles de `user_roles`; un usuario puede tener varios |

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="../images/image-status-dark.png">
  <img alt="Estados de product_images.status: PROCESSING pasa a READY con el callback de Lambda, PROCESSING podría pasar a FAILED pero no se usa, y READY se elimina" src="../images/image-status.png">
</picture>

- Solo las imágenes `READY` se exponen como `thumbnailUrl`/`mediumUrl` del producto.
- `FAILED` existe en el enum pero **ningún código lo asigna**: si Lambda falla de forma
  definitiva, la imagen se queda en `PROCESSING` (ver [deudas](#-deudas-y-riesgos)).

**Dirección del movimiento**

| Tipo | Efecto en el stock | Categoría |
|------|--------------------|-----------|
| `PURCHASE_ENTRY` | suma | entrada |
| `TRANSFER_ENTRY` | suma | entrada |
| `ADJUSTMENT_POS` | suma | entrada |
| `SALE_EXIT` | resta | salida |
| `TRANSFER_EXIT` | resta | salida |
| `ADJUSTMENT_NEG` | resta | salida |

---

## 🧮 Reglas de integridad y negocio

### 🔢 Unicidad

| Regla | Tabla |
|-------|-------|
| Nombre y abreviatura únicos | `measurement_units` |
| Nombre único | `categories` |
| NIT único | `suppliers` |
| Código único | `warehouses` |
| SKU y código de barras únicos | `products` |
| Un registro de stock por producto y bodega | `inventories` |

`products.barcode` es UNIQUE pero **nullable**: PostgreSQL permite múltiples `NULL`, así que
varios productos pueden no tener código de barras.

### 📐 Unidades de medida

- Una **unidad base** (`is_base_unit = true`) no puede tener `base_unit_id` ni
  `conversion_factor`.
- Una **unidad derivada** debe declarar ambos, y su base debe: existir, estar activa, ser base y
  ser del **mismo tipo**.
- `is_base_unit` y `base_unit_id` son **inmutables** después de crear la unidad; de
  `conversion_factor` solo se puede actualizar el valor.
- No se puede borrar una unidad que sea base de otras (se valida antes de eliminar).

### 📦 Productos e imágenes

- El SKU lo genera el backend (`SkuGenerator`) y es único; el código de barras se valida como
  único **solo si se envía**.
- Al confirmar la subida, la imagen nace en `PROCESSING` y el backend le asigna el `id` antes de
  firmar la URL (de ahí que `ProductImage` implemente `Persistable`).
- `products.main_image_key` es un puntero denormalizado a la imagen principal, en paralelo a
  `product_images.is_main`.

### 📊 Stock

- Cantidad disponible para vender = `quantity - reserved_quantity`.
- Un movimiento de salida se rechaza con `BusinessException("INSUFFICIENT_STOCK")` (HTTP 409) si
  la cantidad pedida supera la disponible.
- Cada línea guarda `previous_stock` y `current_stock`: es un snapshot, no un cálculo derivado.
- Si el par producto-bodega no existe, el movimiento lo crea con `quantity = 0` antes de aplicarlo.

### 🗑 Borrados

| Se borra | Qué pasa | Respuesta |
|----------|----------|-----------|
| Categoría con productos | Pre-chequeo cuenta productos activos **e inactivos** | `409 category-in-use` |
| Proveedor | `products.supplier_id` y `inventory_movements.supplier_id` pasan a `NULL` | `204`, se pierde el histórico |
| Unidad base con derivadas | Pre-chequeo del servicio | `409 conflict` |
| Unidad usada por productos | La FK no tiene cascade | **500** `internal-error` |
| Bodega con inventario | `inventories` se borran en cascada | `204` |
| Bodega con movimientos | La FK del movimiento no tiene cascade | **500** `internal-error` |
| Producto con movimientos | La FK de `movement_details` no tiene cascade | **500** `internal-error` (y las imágenes en S3 ya se borraron) |
| Producto sin movimientos | Imágenes e inventarios se borran en cascada | `204` |

No existe endpoint para borrar movimientos: el histórico es inmutable por diseño (solo se
agregan líneas con `POST /{id}/details`). Las imágenes se borran de a una con
`DELETE /api/products/{productId}/images/{imageId}`, que elimina los tres objetos de S3, la fila
y limpia `products.main_image_key` si apuntaba a esa imagen.

---

## ⚡ Índices

La regla del proyecto está en [`backend/README.md`](README.md#índices): un UNIQUE ya crea su índice y
no se repite; un UNIQUE compuesto cubre su primera columna.

| Tabla | Índices | Sirve a |
|-------|---------|---------|
| `categories` | `is_active` | Listados activos |
| `measurement_units` | `type`, `is_active`, `base_unit_id`, `is_base_unit` | Filtros del catálogo y validación de unidades derivadas |
| `suppliers` | `nit`, `is_active` | Búsqueda por NIT y listado activo |
| `warehouses` | `code`, `is_active` | Búsqueda por código y listado activo |
| `products` | `is_active`, `category_id`, `unit_id`, `supplier_id` | Filtros y joins del catálogo |
| `product_images` | `product_id`, `(product_id, created_at)`, `status` | Galería ordenada por fecha y barrido por estado |
| `inventories` | `warehouse_id`, `product_id` | Stock por bodega/producto |
| `inventory_movements` | `warehouse_id`, `supplier_id`, `created_at` | Historial filtrado y resumen diario del dashboard |
| `movement_details` | `movement_id`, `product_id` | Detalle del movimiento y trazabilidad por producto |
| `users` | `is_active`, `deleted_at` | Listados y soft delete |
| `user_roles` | `role` | Filtro por rol |
| `idempotency_keys` | `expires_at` | Purga de claves vencidas |
| `persistent_logins` | `username` | Búsqueda de tokens por usuario |

Además de la PK, cuentan los índices implícitos de cada UNIQUE. Eso deja **7 índices** en
`products` y `measurement_units`, por encima del máximo de 5 que recomienda la guía interna.

---

## 🗄 Historial de migraciones

| Versión | Archivo | Crea |
|---------|---------|------|
| `V20260510001` | `create_measurement_units.sql` | `measurement_units` (auto-referencia) |
| `V20260510002` | `create_categories.sql` | `categories` |
| `V20260510003` | `create_suppliers.sql` | `suppliers` |
| `V20260510004` | `create_warehouses.sql` | `warehouses` |
| `V20260510005` | `create_products.sql` | `products` + FKs a catálogo |
| `V20260510006` | `create_product_images.sql` | `product_images` |
| `V20260510007` | `create_inventories.sql` | `inventories` |
| `V20260510008` | `create_inventory_movements.sql` | `inventory_movements` + `movement_details` |
| `V20261130001` | `create_users_and_remember_me.sql` | `users` + `persistent_logins` |
| `V20261130002` | `user_roles_soft_delete_and_last_login.sql` | `user_roles`, `last_login_at`, `deleted_at` |
| `V20261201001` | `add_idx_inventory_movements_created_at.sql` | Índice `created_at` para el resumen del dashboard |
| `V20261201002` | `add_listing_created_at_indexes.sql` | Índices `created_at` para listados |
| `V20261202001` | `add_supervisor_and_consultor_roles.sql` | Roles `SUPERVISOR` y `CONSULTOR` |
| `V20261204001` | `create_idempotency_keys.sql` | `idempotency_keys` (ADR-0033) |

Orden de aplicación: el de los `include` en `db.changelog-master.yaml`, que es cronológico.
Nunca se modifica un archivo ya aplicado (ver
[arquitectura](../architecture.md#-base-de-datos-y-migraciones-liquibase)).

> **Datos semilla (solo dev):** `db/changelog/seed/V20261201003__seed_dev_data.sql` no forma parte
> del changelog maestro. Se incluye desde `db.changelog-dev.yaml` y solo se aplica con el perfil
> `dev`, cuando las tablas de catálogo/stock están vacías. No cambia el esquema ni el modelo; se
> recarga con `make seed` (borra el volumen). Ver
> [ADR-0035](../adr/0035-datos-semilla-solo-en-desarrollo.md).

### 📏 Convenciones de migración

- **Naming:** `V{YYYYMMDD}{NNN}__{descripcion}.sql`, por ejemplo
  `V20260510001__create_measurement_units.sql`.
- **Regla absoluta:** un SQL ya aplicado no se modifica; el cambio va en una migración nueva.
- **Orden:** se aplica el orden de los `include` del master YAML; mantenerlo cronológico.
- **Una migración = un cambio coherente.** No mezclar DDL de tablas distintas sin relación.
- **Tests de integración:** Liquibase corre antes que Hibernate también en Testcontainers.

---

## ⚠ Deudas y riesgos

Hallazgos comprobados sobre el esquema actual. No son bugs abiertos: son deuda documentada.

| # | Hallazgo | Impacto |
|---|----------|---------|
| 1 | `suppliers.nit` y `warehouses.code` tienen UNIQUE **y** un índice propio | Índice redundante: escribe más de lo necesario |
| 2 | `product_images.product_id` es redundante con `(product_id, created_at)`; `inventories.product_id` lo es con el UNIQUE `(product_id, warehouse_id)` | Dos índices que no aportan |
| 3 | `products` y `measurement_units` superan el máximo de 5 índices de la guía | Coste de escritura y ruido en el planificador |
| 4 | Borrar unidad, bodega o producto referenciado devuelve **500**, no 409 | El cliente no puede distinguir "conflicto" de "error del servidor" |
| 5 | `ProductService.deleteProduct` borra objetos de S3 **antes** del delete en BD | Si la FK falla, quedan filas apuntando a imágenes inexistentes |
| 6 | `ImageStatus.FAILED` nunca se asigna | Una imagen que falla en Lambda queda en `PROCESSING` indefinidamente |
| 7 | `product_images` no tiene `updated_at` ni `version` | Sin optimistic locking ni rastro de cambios de estado |
| 8 | `products.main_image_key` y `product_images.is_main` son dos fuentes de verdad | Pueden desincronizarse |
| 9 | `BusinessException.code` no se serializa en el `ProblemDetail` | El cliente solo ve `detail`, no el código de negocio |
| 10 | `movement_details` no tiene UNIQUE `(movement_id, product_id)` | El mismo producto puede repetirse en un movimiento y suma dos veces |

---

## ➕ Cómo cambiar el modelo

1. **Migración nueva.** Crear `V{YYYYMMDD}{NNN}__{descripcion}.sql`; nunca editar una aplicada.
2. **Incluirla en el master.** Agregar su `include` al final de `db.changelog-master.yaml`.
3. **Un cambio coherente por archivo.** Si toca dos tablas, que sea por una razón única.
4. **Actualizar la entidad** en el mismo commit; `ddl-auto: validate` falla si divergen.
5. **Revisar índices**: ¿la nueva columna se filtra o se une? ¿el UNIQUE ya crea el índice?
   Mantener el máximo de 5 por tabla.
6. **Revisar borrados**: si la nueva FK apunta a datos maestros, decidir `CASCADE` / `SET NULL`
   / `RESTRICT` y reflejarlo en la [matriz de relaciones](#-matriz-de-relaciones).
7. **Actualizar este documento**: ER, catálogo y, si aplica, deudas.
8. **Verificar**: `./gradlew bootRun` (Liquibase + validate) y `./gradlew test` (Testcontainers
   aplica las migraciones desde cero).

---

## 📚 Documentos relacionados

| Documento | Contenido |
|-----------|-----------|
| [`architecture.md`](../architecture.md) | Arquitectura general, migraciones y flujo de imágenes |
| [`Backend`](README.md) | Entidades JPA, reglas de índices y tipos de columna |
| [`API conventions`](api-conventions.md) | Convenciones REST (desactualizado en errores y paginación) |
| [`operations/deployment.md`](../operations/deployment.md) | Build, variables de producción y CI |
| [`AGENTS.md`](../../AGENTS.md) | Reglas de trabajo para colaboradores y agentes |

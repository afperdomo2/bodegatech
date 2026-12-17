# Convenciones de API — BodegaTech

> [← Documentación](../README.md) · [Backend](README.md)

## Envelope de respuesta

Las respuestas exitosas usan `ApiResponse<T>`:
```json
{ "success": true, "message": "...", "data": { ... } }
```

Los errores **no** usan ese envelope: usan RFC 9457 `ProblemDetail` con
`Content-Type: application/problem+json`:
```json
{
  "type": "https://bodegatech.com/errors/validation-error",
  "title": "Errores de validación",
  "status": 400,
  "detail": "Se encontró 1 error de validación en la solicitud",
  "instance": "/api/products",
  "timestamp": "2026-12-04T15:00:00.000",
  "errors": { "page": "Valor 'abc' inválido. Se esperaba un número entero" }
}
```

La propiedad `errors` solo aparece cuando hay errores por campo. Los 403 del
callback interno también usan `ProblemDetail`.

> **Excepción:** los endpoints de infraestructura de Actuator (`/actuator/health`,
> `/actuator/health/liveness`, `/actuator/health/readiness`) no usan ni `ApiResponse`
> ni `ProblemDetail`. Devuelven el formato estándar de Spring Boot
> (`{"status":"UP"}`) con `200`/`503`, porque los consumen orquestadores y
> balanceadores. Ver `docs/operations/deployment.md` → **Health checks**.

## Autenticación

- `POST /api/auth/register` → `201` + `ApiResponse<AuthUserDto>`.
- `POST /api/auth/login` → `200` + `ApiResponse<AuthUserDto>` + cookie de sesión.
  Tras varios fallos seguidos para una cuenta, responde `429` con `Retry-After`.
- `GET /api/auth/me` → `200` + `ApiResponse<AuthUserDto>`; `401` sin sesión.
- `PATCH /api/auth/me` → actualiza el nombre del usuario autenticado (email y roles son de solo lectura).
- `PATCH /api/auth/password` → `204`; verifica `currentPassword`, guarda `newPassword` y revoca las demás sesiones y remember-me.
- `POST /api/auth/logout` → `204`; invalida sesión y remember-me.
- El resto de `/api/**` exige sesión: `401` `ProblemDetail` sin ella.
- Usuario sin permisos o CSRF inválido → `403` `ProblemDetail`.

## Idempotencia en POST

Los `POST` de escritura pueden reintentarse sin duplicar el efecto. El cliente envía
`Idempotency-Key` con un identificador de **la intención**, no de la petición: si la
respuesta se pierde y se reintenta, se reutiliza la misma clave.

| | |
|---|---|
| Cabecera | `Idempotency-Key` |
| Formato | `[A-Za-z0-9._-]{1,64}` (la SPA usa UUID v4) |
| Obligatoria en | `POST /api/movements` |
| Sin cabecera o formato inválido | `400` `problem+json` con `errors["Idempotency-Key"]` |

| Situación | Respuesta |
|---|---|
| Clave nueva | Ejecuta y devuelve el status real (`201`) |
| Reintento: misma clave y mismo cuerpo, ya completada | **Mismo status y body** de la primera vez + `Idempotency-Replayed: true` |
| Misma clave con **otro cuerpo** | `409` (`type: conflict`, detalle "La clave ya se usó con un cuerpo distinto") |
| Misma clave mientras la original sigue ejecutándose | `409` (`type: conflict`, detalle "Hay otra petición idéntica en curso") |

La ventana es de **24 h** para respuestas completadas; una ejecución en curso se
considera abandonada a los 5 min. La clave se guarda por usuario, método y ruta: la
misma clave en otro endpoint no devuelve la respuesta equivocada.

### Cómo adoptarlo en un formulario nuevo

1. Backend: añadir la ruta a `IdempotencyFilter.REQUIRED_PATHS` (una línea).
2. Controlador: recibir `@RequestHeader(IdempotencyKeys.HEADER)` y llamar
   `IdempotencyKeys.requireValid(...)` al inicio.
3. Frontend: generar `crypto.randomUUID()` en el state service al primer envío,
   conservarla mientras el cuerpo no cambie, limpiarla tras un `2xx` y pasarla al
   `ApiService.post(endpoint, body, { 'Idempotency-Key': key })`.

No hay variable de entorno ni interruptor: el mecanismo siempre está activo. Ver
[ADR-0033](../adr/0033-idempotencia-en-post-con-tabla-de-claves.md).

## Roles

Los roles son `ADMIN`, `SUPERVISOR`, `OPERADOR` y `CONSULTOR`. Cada endpoint declara sus
roles con `@PreAuthorize`; Swagger los muestra al final del título con iconos y en la
descripción con la línea `**Roles:** ...`. La matriz completa está en
[ADR-0020](../adr/0020-modelo-de-cuatro-roles-y-autorizacion-por-endpoint.md).

| Icono | Rol |
|---|---|
| 🛡️ | `ADMIN` |
| 📋 | `SUPERVISOR` |
| 📦 | `OPERADOR` |
| 👁️ | `CONSULTOR` |

## Usuarios (solo ADMIN)

- `GET /api/users?page=1&size=10&sortBy=createdAt&direction=DESC&isActive=&role=&q=&deleted=false`
- `GET /api/users/stats` → `UserStatsDto` (`total`, `active`, `inactive`, `deleted`).
- `GET /api/users/{id}` → `UserDetail`.
- `POST /api/users` → `201` con nombre, email, contraseña, roles e `isActive`.
- `PATCH /api/users/{id}` → nombre, email, roles o `isActive`.
- `DELETE /api/users/{id}` → `204`; borrado lógico (`deletedAt`), no físico.
- Todos requieren `hasRole('ADMIN')`; cualquier otro rol recibe `403`.

## Códigos HTTP

| Situación | Código |
|-----------|--------|
| Lectura / actualización OK | 200 |
| Creación OK | 201 |
| Eliminación OK | 204 No Content |
| Parámetro o campo inválido | 400 |
| Valor de negocio inválido (cruce de campos) | 400 |
| No autenticado | 401 |
| Sin permisos | 403 |
| Recurso no encontrado | 404 |
| Método HTTP no permitido | 405 |
| Conflicto de negocio | 409 |
| `Content-Type` no soportado | 415 |
| Cuerpo de la petición mayor de 1 MB | 413 |
| Demasiadas peticiones o intentos fallidos | 429 |
| Error interno | 500 |

Un parámetro inválido (`page=abc`, `size=0`, `direction=sideways`,
`warehouseId=xyz`, `days=0` fuera de rango…) **siempre** responde 400; no se
corrige en silencio.

Los **429** de login y registro usan `type = too-many-requests`, incluyen la
cabecera `Retry-After` (segundos) y se producen por dos motivos: límite de
peticiones por IP o demasiados intentos fallidos en una cuenta. Ver
[ADR-0032](../adr/0032-rate-limiting-y-proteccion-de-fuerza-bruta.md).

## Paginación

Las listas paginadas retornan `ApiResponse<PagedResponse<T>>`:
```json
{
  "success": true,
  "data": {
    "items": [...],
    "currentPage": 1,
    "pageSize": 10,
    "totalElements": 42,
    "totalPages": 5,
    "isLast": false
  }
}
```

Query params estándar, iguales en todos los listados:

| Parámetro | Regla |
|---|---|
| `page` | Entero ≥ 1. `page=1` es la primera página. |
| `size` | Entero entre 1 y 100. |
| `sortBy` | Uno de los campos permitidos del recurso. |
| `direction` | `ASC`/`DESC`, sin distinguir mayúsculas. |
| `q` | Texto de búsqueda libre, máximo 200 caracteres. |

Un valor fuera de esas reglas responde **400** con `errors.<param>`. `sortBy`
nunca cae en un campo por defecto: un valor desconocido es 400.
`direction` acepta `asc` y `ASC`; `sideways` es 400.

Un campo JSON que no existe en el DTO también es **400**: el body se valida
contra el contrato (`fail-on-unknown-properties`) y el error aparece en
`errors.<campo>`. Los campos de texto respetan el límite de su columna y de su
regla de negocio; un valor demasiado largo es 400, no un 500 de base de datos.

Filtros comunes: `isActive` (tri-estado: `true`/`false`/omitido), `q` (búsqueda
libre, máximo 200 caracteres), `warehouseId`, `productId`, `lowStock`, `role`,
`type`, `isBase` y `deleted`. Los filtros no aplicables a un recurso simplemente
no existen.

Los listados con filtro de estado exponen `GET /api/{recurso}/stats`, que devuelve
`ApiResponse<StatusStatsDto>` con `total`, `active` e `inactive`. Inventario usa
`GET /api/inventories/stats` con `total` y `lowStock` (acepta `warehouseId`).

## Mapeo de endpoints REST por recurso

```
POST   /api/{recursos}        → ApiResponse<{Resource}Dto>          (201)
GET    /api/{recursos}        → ApiResponse<PagedResponse<{Resource}SummaryDto>>  (200)
GET    /api/{recursos}/{id}   → ApiResponse<{Resource}Detail>        (200)
PATCH  /api/{recursos}/{id}   → ApiResponse<{Resource}Dto>          (200)
DELETE /api/{recursos}/{id}   → ApiResponse<Void>                    (204)
```

## Tipos de DTOs

| DTO | Campos | Cuándo se usa |
|-----|--------|---------------|
| `{Resource}Dto` | id + campos clave + createdAt | Respuesta de POST y PATCH |
| `{Resource}SummaryDto` | igual que Dto (alias) | Listado paginado GET / |
| `{Resource}Detail` | todo + `version` + `updatedAt` + relaciones | GET /{id} |
| `Create{Resource}Request` | campos editables | Body del POST |
| `Update{Resource}Request` | campos editables | Body del PATCH |

`{Resource}Detail` extiende `{Resource}SummaryDto` y agrega `version`, `updatedAt`, y relaciones completas (objetos anidados, no solo IDs).

## Errores de validación (400)

Los errores por campo van en la propiedad `errors` del `ProblemDetail`:
```json
{
  "type": "https://bodegatech.com/errors/validation-error",
  "title": "Errores de validación",
  "status": 400,
  "detail": "Se encontraron 2 errores de validación en la solicitud",
  "instance": "/api/products",
  "timestamp": "2026-12-04T15:00:00.000",
  "errors": {
    "name": "El nombre es requerido",
    "abbreviation": "La abreviación no puede exceder 20 caracteres"
  }
}
```

El frontend normaliza el error en `error.interceptor.ts` y expone
`AppError.fieldErrors`; los formularios lo reciben como `input()`.

## Cuerpo demasiado grande (413)

Un cuerpo de más de **1 MB** se corta en `RequestBodyLimitFilter` antes de llegar al
controlador (también con `Transfer-Encoding: chunked`) y responde:

```json
{
  "type": "https://bodegatech.com/errors/payload-too-large",
  "title": "Cuerpo de la petición demasiado grande",
  "status": 413,
  "detail": "El cuerpo de la petición supera el máximo permitido de 1 MB",
  "instance": "/api/products",
  "timestamp": "2026-12-04T15:00:00.000"
}
```

Las subidas de imágenes no pasan por este límite: van directas a S3 con URL prefirmada.

## URLs de desarrollo

- Backend: `http://localhost:8080/api`
- Swagger UI: `http://localhost:8080/swagger-ui.html`
- OpenAPI JSON: `http://localhost:8080/docs`
- Frontend: `http://localhost:4200`

## Modelos TypeScript — ubicación

```
frontend/src/app/core/models/
├── requests/
│   └── {entity}.requests.ts    ← Create*Request, Update*Request
├── responses/
│   └── {entity}.responses.ts   ← *Dto, *SummaryDto, *Detail
└── api.models.ts               ← ApiResponse<T>, PagedResponse<T>
```

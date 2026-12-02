# Convenciones de API — BodegaTech

## Envelope de respuesta

Todas las respuestas usan `ApiResponse<T>`:
```json
{ "success": true, "message": "...", "data": { ... } }
```

Errores:
```json
{ "success": false, "message": "Descripción del error", "data": null }
```

> **Excepción:** los endpoints de infraestructura de Actuator (`/actuator/health`,
> `/actuator/health/liveness`, `/actuator/health/readiness`) no usan `ApiResponse`.
> Devuelven el formato estándar de Spring Boot (`{"status":"UP"}`) con `200`/`503`,
> porque los consumen orquestadores y balanceadores. Ver `docs/deployment.md` →
> **Health checks**.
>
> ⚠️ **Desactualizado en errores:** el código usa RFC 9457 `ProblemDetail`
> (`application/problem+json`), no `{ success: false }`. Los conflictos de negocio son
> **409**, no 422. El código manda.

## Autenticación

- `POST /api/auth/register` → `201` + `ApiResponse<AuthUserDto>`.
- `POST /api/auth/login` → `200` + `ApiResponse<AuthUserDto>` + cookie de sesión.
- `GET /api/auth/me` → `200` + `ApiResponse<AuthUserDto>`; `401` sin sesión.
- `PATCH /api/auth/me` → actualiza el nombre del usuario autenticado (email y roles son de solo lectura).
- `PATCH /api/auth/password` → `204`; verifica `currentPassword`, guarda `newPassword` y revoca las demás sesiones y remember-me.
- `POST /api/auth/logout` → `204`; invalida sesión y remember-me.
- El resto de `/api/**` exige sesión: `401` `ProblemDetail` sin ella.
- Usuario sin permisos o CSRF inválido → `403` `ProblemDetail`.

## Roles

Los roles son `ADMIN`, `SUPERVISOR`, `OPERADOR` y `CONSULTOR`. Cada endpoint declara sus
roles con `@PreAuthorize`; Swagger los muestra al final del título con iconos y en la
descripción con la línea `**Roles:** ...`. La matriz completa está en
[ADR-0020](adr/0020-modelo-de-cuatro-roles-y-autorizacion-por-endpoint.md).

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
| Error de validación (campos) | 400 |
| Recurso no encontrado | 404 |
| Error de negocio (regla violada) | 422 |
| Error interno | 500 |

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
    "totalPages": 5
  }
}
```

Query params estándar: `?page=1&size=10` (la primera página es `page=1`)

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

El backend retorna errores por campo en el body:
```json
{
  "success": false,
  "message": "Error de validación",
  "fieldErrors": {
    "name": "El nombre es requerido",
    "abbreviation": "La abreviación no puede exceder 20 caracteres"
  }
}
```

En el frontend, el state service los almacena en `_fieldErrors = signal<Record<string, string>>({})` y los pasa como `input()` a los formularios.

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

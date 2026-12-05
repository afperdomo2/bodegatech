# ADR-0011: Gestión de usuarios, multi-rol y soft delete

- **Estado:** Aceptada
- **Fecha:** 2026-12-01
- **Decisores:** Equipo BodegaTech
- **Relacionado:** [ADR-0010](0010-autenticacion-con-sesion-http-only.md)

## Contexto

La autenticación ya existe, pero los usuarios solo pueden crearse por registro público o
bootstrap. El administrador necesita crear, editar, desactivar, eliminar lógicamente y
restablecer contraseñas sin perder trazabilidad. También se necesita autorización por rol
en endpoints, empezando por `/api/users/**`.

Un usuario puede necesitar más de un rol. El modelo inicial tenía un único `role` en
`users`; se evaluó mantenerlo, usar un array PostgreSQL o una tabla intermedia.

## Decisión

«Usamos una tabla `user_roles` para asignar varios roles por usuario y `@EnableMethodSecurity`
con `@PreAuthorize` para autorizar endpoints. Los usuarios se eliminan lógicamente con
`deleted_at` y se desactivan con `is_active`; ambos estados revocan sesiones y remember-me.»

- `UserRole` sigue siendo un enum (`ADMIN`, `OPERADOR`), ahora en `module/user/enums`.
- `user_roles` tiene FK a `users` y una fila por rol.
- `/api/users/**` exige `hasRole('ADMIN')`.
- El patrón para endpoints compartidos es `hasAnyRole('ADMIN','OPERADOR')`.
- `is_active=false` desactiva temporalmente; `deleted_at` es borrado lógico.
- `last_login_at` se actualiza en login.
- El reset de contraseña es un endpoint propio y revoca sesiones.
- `SessionRegistry` + `HttpSessionEventPublisher` permiten expirar sesiones al cambiar
  rol, estado, email o contraseña; `PersistentTokenRepository.removeUserTokens` revoca
  remember-me.

## Alternativas consideradas

| Alternativa | Pros | Contras | Por qué no |
|-------------|------|---------|------------|
| Un rol por usuario | Modelo simple, sin tabla extra | No permite ADMIN + OPERADOR | El requisito pide varios roles por usuario |
| Array `VARCHAR[]` o JSONB | Sin tabla intermedia | Filtros por rol con SQL nativo, sin FK, `Specification` más difícil | La tabla intermedia es más estándar y consultable |
| Borrado físico | Libera email y filas | Rompe historial y futuras FK | Se pierde trazabilidad |
| Solo `is_active` | Simple | No distingue desactivar de eliminar | El usuario pidió separar ambos conceptos |
| Tabla de permisos granular | Máxima flexibilidad | Más complejidad y UI | Roles cubren el MVP; permisos quedan para después |

## Consecuencias

- **Positivas:**
  - El administrador gestiona usuarios desde `/admin`.
  - Varios roles por usuario y endpoints con `hasAnyRole`.
  - Desactivar/eliminar revoca el acceso de inmediato.
  - El borrado lógico conserva historial y relaciones.
  - `last_login_at` mejora la operación.

- **Negativas / deuda asumida:**
  - `SessionRegistry` es por instancia; con varias instancias hará falta Spring Session.
  - El email de un usuario eliminado sigue ocupado; se puede cambiar manualmente.
  - No hay permisos granulares ni auditoría de cambios de usuario.
  - El reset de contraseña no fuerza cambio en el siguiente login.
  - El administrador no puede cambiar su propio rol ni desactivarse/eliminarse.

- **Neutras:**
  - Los endpoints existentes siguen accesibles para cualquier usuario autenticado.
  - El callback de Lambda sigue usando `X-Internal-Api-Key`.

## Referencias

- [`docs/architecture.md`](../architecture.md)
- [`docs/backend/README.md`](../backend/README.md)
- [`docs/frontend/README.md`](../frontend/README.md)
- [Spring Security — Method Security](https://docs.spring.io/spring-security/reference/servlet/authorization/method-security.html)
- [Spring Security — Session Management](https://docs.spring.io/spring-security/reference/servlet/authentication/session-management.html)

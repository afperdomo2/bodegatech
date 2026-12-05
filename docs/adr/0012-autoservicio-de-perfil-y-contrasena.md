# ADR-0012: Autoservicio de perfil y contraseña

- **Estado:** Aceptada
- **Fecha:** 2026-12-01
- **Decisores:** Equipo BodegaTech
- **Relacionado:** [ADR-0010](0010-autenticacion-con-sesion-http-only.md), [ADR-0011](0011-gestion-de-usuarios-multi-rol-y-soft-delete.md)

## Contexto

El [ADR-0011](0011-gestion-de-usuarios-multi-rol-y-soft-delete.md) incluyó un reset de
contraseña administrativo (`PATCH /api/users/{id}/password`) como si fuera la vía normal para
cambiar una contraseña. En la práctica eso obliga al administrador a conocer o definir la
contraseña permanente de otra persona, y deja al usuario sin un lugar propio donde gestionar
sus datos.

El flujo esperado en una aplicación con cuentas es otro: cada persona entra a su perfil, cambia
su contraseña conociendo la actual y el administrador solo gestiona identidad, roles y estado.
Un reset administrativo solo tiene sentido como recuperación (contraseña olvidada), y eso
requiere verificación previa o una contraseña temporal con cambio obligatorio.

## Decisión

«El cambio de contraseña es autoservicio desde `Mi perfil`. Se elimina el reset administrativo
de `/api/users/**` y el administrador nunca define la contraseña de otro usuario.»

- `PATCH /api/auth/me` actualiza solo el nombre del usuario autenticado.
- `PATCH /api/auth/password` recibe `currentPassword` y `newPassword`, verifica la actual,
  conserva la sesión que hace el cambio y revoca las demás sesiones y los tokens de
  remember-me.
- Se elimina `PATCH /api/users/{id}/password`, su DTO y su acción en `/admin`.
- Email y roles son de solo lectura en el perfil: los sigue gestionando un administrador.
- El topbar expone un menú de cuenta (`bt-user-menu`) con `Mi perfil` y `Cerrar sesión`; la
  página vive en `/profile` y está disponible para cualquier usuario autenticado.

## Alternativas consideradas

| Alternativa | Pros | Contras | Por qué no |
|-------------|------|---------|------------|
| Mantener el reset administrativo | Recuperación inmediata si se olvida la contraseña | El admin conoce la contraseña permanente; sin auditoría | Se aleja del flujo normal y no resuelve el autoservicio |
| Reset + `mustChangePassword` | Recuperación real con contraseña temporal | Columna nueva, pantalla de cambio obligatorio y más alcance | Se pospone hasta implementar recuperación verificada |
| Solo ocultar el botón en el frontend | Cambio mínimo | Deja un endpoint administrativo vivo y sin uso | Superficie de ataque innecesaria |
| Autoservicio sin pedir la contraseña actual | Más simple | Cualquiera con la sesión abierta podría cambiarla | La contraseña actual es la prueba de identidad |

## Consecuencias

- **Positivas:**
  - Cada usuario gestiona su propia contraseña sin intermediarios.
  - El administrador deja de conocer contraseñas ajenas.
  - Cambiar la contraseña cierra las demás sesiones y el remember-me, sin expulsar la actual.
  - `/admin` queda enfocado en identidad, roles y estado.

- **Negativas / deuda asumida:**
  - No hay recuperación automática si el usuario olvida su contraseña; hace falta un flujo de
    recuperación verificado (email o reset con contraseña temporal y `mustChangePassword`).
  - Un administrador no puede restablecer el acceso de otro usuario desde la interfaz.
  - El perfil no permite cambiar el email; ese cambio sigue siendo administrativo.

- **Neutras:**
  - Los endpoints de perfil comparten el prefijo `/api/auth` y la sesión existente.
  - `AuthUserDto` expone `lastLoginAt` y `createdAt` para mostrar contexto en el perfil.

## Referencias

- [`docs/backend/api-conventions.md`](../backend/api-conventions.md)
- [`docs/backend/README.md`](../backend/README.md)
- [`docs/frontend/README.md`](../frontend/README.md)
- [`docs/architecture.md`](../architecture.md)
- [Spring Security — Password Encoding](https://docs.spring.io/spring-security/reference/features/authentication/password-storage.html)

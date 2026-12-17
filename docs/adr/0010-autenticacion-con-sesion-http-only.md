# ADR-0010: Autenticación con sesión HttpOnly y remember-me persistente

- **Estado:** Aceptada
- **Fecha:** 2026-11-30
- **Decisores:** Equipo BodegaTech
- **Relacionado:** [ADR-0001](0001-errores-rfc-9457.md), [ADR-0005](0005-prefijo-api-explicito-sin-context-path.md)

## Contexto

BodegaTech es una SPA Angular que consume una API Spring Boot en el mismo dominio
funcional. Hasta ahora `/login` era una maqueta sin autenticación real. El MVP necesita
registro, login, cierre de sesión y protección de endpoints, sin autorización por roles
todavía.

Los usuarios trabajan en equipos personales y necesitan mantener la sesión iniciada por
comodidad. La app móvil es una posibilidad futura, sin fecha. El despliegue actual es una
sola instancia y ya existe PostgreSQL.

La decisión debía priorizar:

- Poder cerrar una sesión robada de inmediato.
- No exponer credenciales a JavaScript.
- Mantener la sesión iniciada en equipos personales sin sesiones eternas.
- Dejar preparado el modelo de roles para la autorización posterior.
- No introducir JWT si no aportaba una ventaja real.

## Decisión

«Usamos autenticación por sesión HTTP con cookie `HttpOnly` y un token persistente de
remember-me almacenado en PostgreSQL. No se emiten JWT.»

- Spring Security gestiona la sesión (`BODEGATECH_SESSION`) y la protección CSRF.
- La sesión vive en memoria de Tomcat; el token de remember-me vive en la tabla
  `persistent_logins` y rota en cada uso.
- El login acepta `rememberMe`; si es verdadero se emite el token persistente.
- Los usuarios tienen un rol (`ADMIN` / `OPERADOR`) que se expone como authority, pero
  todavía no se aplica autorización.
- El primer `ADMIN` se crea con `AdminBootstrap` desde variables de entorno, no con una
  migración con contraseña.

## Alternativas consideradas

| Alternativa | Pros | Contras | Por qué no |
|-------------|------|---------|------------|
| JWT en `localStorage` + `Authorization` | Simple, sin CSRF, funciona en móvil | XSS roba el token, logout solo del cliente, revocación difícil | La seguridad y el control de sesión son prioritarios |
| JWT en cookie `HttpOnly` + CSRF | No expone el token a JS, apto para móvil con Bearer | Sin estado; requiere blacklist/`tokenVersion` para revocar; misma complejidad CSRF | No aporta ventaja frente a sesión en un monolito |
| Sesión en memoria solamente | Muy simple, revocación inmediata | Se pierde al reiniciar y no se comparte entre instancias | Se complementa con remember-me persistente |
| Spring Session JDBC desde el inicio | Sesiones persistentes y compartidas | Tablas y escrituras adicionales; aún no hay multi-instancia | Se puede añadir después sin cambiar la SPA |
| Token opaco `Bearer` desde el inicio | Revocación inmediata y apto para móvil | Más código propio y una consulta por petición | Mobile aún no tiene fecha |

## Consecuencias

- **Positivas:**
  - La sesión se revoca de inmediato invalidándola en el servidor.
  - La cookie de sesión no es legible por JavaScript.
  - El remember-me permite mantener la sesión en equipos personales sin una cookie de
    sesión eterna; el token rota y se puede revocar.
  - Los roles quedan en el modelo y en los authorities para la autorización futura.
  - Swagger documenta el esquema de cookie y muestra el candado en los endpoints protegidos.

- **Negativas / deuda asumida:**
  - La sesión en memoria se pierde al reiniciar el backend; los usuarios con remember-me
    vuelven a entrar automáticamente.
  - Si se escala a varias instancias habrá que añadir Spring Session JDBC o Redis.
  - No hay tests nuevos de autenticación por indicación del alcance; la cobertura de líneas
    queda en el límite y la verificación de JaCoCo puede fallar.
  - No hay recuperación de contraseña, verificación de email, MFA ni rate limiting todavía.
  - El registro abierto en producción debe deshabilitarse o controlarse por política.

- **Neutras:**
  - El callback interno de Lambda sigue usando `X-Internal-Api-Key`, no sesión.
  - La app móvil futura podrá usar tokens opacos respaldados por el servidor sin rehacer la
    web.

## Referencias

- [Spring Security — Session Management](https://docs.spring.io/spring-security/reference/servlet/authentication/session-management.html)
- [Spring Security — Remember Me](https://docs.spring.io/spring-security/reference/servlet/authentication/rememberme.html)
- [Spring Security — CSRF for SPA](https://docs.spring.io/spring-security/reference/servlet/exploits/csrf.html#csrf-integration-javascript-spa)
- [`docs/architecture.md`](../architecture.md)
- [`docs/operations/deployment.md`](../operations/deployment.md)

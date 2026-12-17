# ADR-0028: Persistencia de sesiones de Tomcat en desarrollo

- **Estado:** Aceptada
- **Fecha:** 2026-12-04
- **Decisores:** Equipo BodegaTech
- **Relacionado:** [ADR-0010](0010-autenticacion-con-sesion-http-only.md), [ADR-0012](0012-autoservicio-de-perfil-y-contrasena.md)

## Contexto

La autenticación usa la sesión HTTP en memoria de Tomcat (ADR-0010). Durante el desarrollo el
backend se reinicia con frecuencia (`bootRun` tras cada cambio), y cada reinicio destruye todas
las sesiones: la SPA recibe 401 en `GET /api/auth/me` al recargar y obliga a volver a iniciar
sesión.

La continuidad prevista es el remember-me, pero depende de que el usuario marque «Mantener
sesión iniciada» al entrar y de que el token no se haya revocado (logout, cambio de contraseña,
cambio de rol o email, desactivación). En el día a día eso se traduce en reintroducir
credenciales varias veces por hora, sin aportar ninguna señal sobre producción.

Restricciones a respetar:

- No cambiar el modelo de autenticación ni el comportamiento de `prod`/`staging`.
- No añadir una dependencia ni una tabla nueva para un problema exclusivo de desarrollo.
- No dejar artefactos con `SecurityContext` serializados dentro del repositorio.

## Decisión

«En el perfil `dev`, Tomcat persiste las sesiones en disco con `StandardManager` y las recupera
al arrancar; `prod` y `staging` mantienen las sesiones en memoria.»

- Se activa con `server.servlet.session.persistent` (`SESSION_PERSISTENT`, default `true` en
  `dev`) y se guarda en `server.servlet.session.store-dir` (`SESSION_STORE_DIR`, default
  `<raíz>/.sessions`, ignorado por git).
- La suite E2E arranca con `SESSION_PERSISTENT=false` para no reutilizar sesiones de `dev`.
- `prod` y `staging` no declaran la propiedad: siguen en memoria y con remember-me como
  continuidad.

## Alternativas consideradas

| Alternativa | Pros | Contras | Por qué no |
|-------------|------|---------|------------|
| No hacer nada: entrar de nuevo tras cada reinicio | Cero cambios | Fricción constante en desarrollo | Es el problema que motiva este ADR |
| Spring Session JDBC (sesiones en PostgreSQL) | Sesiones persistentes y compartidas entre instancias | Dependencia nueva, tablas `spring_session*`, configuración y limpieza; afecta a todos los perfiles | Es la solución correcta para multi-instancia, no para la comodidad local; se puede añadir después (ADR-0010) |
| Marcar remember-me por defecto en la SPA | Cero configuración | Contradice el aviso de equipos compartidos y no cubre los casos de revocación | Cambia el comportamiento de seguridad del producto |
| Persistencia de sesión de Tomcat (`StandardManager`) solo en `dev` | Sin dependencias ni tablas; una propiedad; aislado del resto de perfiles | Solo sobrevive a apagados ordenados; fichero local con contextos serializados | Es la que se adopta |

## Consecuencias

- **Positivas:**
  - Un reinicio del backend deja de expulsar a los usuarios en desarrollo.
  - No se toca el modelo de autenticación ni el comportamiento de producción.
  - Sin dependencias nuevas.
- **Negativas / deuda asumida:**
  - Solo funciona con apagado ordenado (`Ctrl+C`, `SIGTERM`); un `kill -9` pierde las sesiones.
  - Tras un refactor de clases serializadas, Tomcat descarta sesiones incompatibles y esos
    usuarios vuelven a entrar (aviso en el log).
  - `.sessions/SESSIONS.ser` contiene `SecurityContext` serializados: no se versiona ni se
    comparte; para invalidar todas las sesiones se borra el directorio con el backend parado.
- **Neutras:**
  - Las sesiones siguen siendo locales a la instancia: no habilita escalar el backend.
  - El servidor de management (`:8081`) comparte el mismo `store-dir`; arranca después del
    principal, no tiene sesiones y no escribe el fichero, así que no interfiere. Solo el
    contexto principal lo lee y lo escribe.
  - Si algún día se adopta Spring Session JDBC, esta configuración se retira.

## Referencias

- [Spring Boot — Server properties (`server.servlet.session.persistent`, `store-dir`)](https://docs.spring.io/spring-boot/appendix/application-properties/index.html)
- [Tomcat — StandardManager](https://tomcat.apache.org/tomcat-10.1-doc/config/manager.html)
- [`docs/operations/deployment.md`](../operations/deployment.md) — sección «Sesión persistente (solo dev)»

# ADR-0023: Imágenes Docker multi-stage y perfil `staging`

- **Estado:** Aceptada
- **Fecha:** 2026-12-02
- **Decisores:** Equipo BodegaTech
- **Relacionado:** [ADR-0015](0015-endurecimiento-de-la-configuracion-de-arranque.md), [ADR-0016](0016-configuracion-runtime-del-frontend-y-validacion-estricta-en-prod.md), [ADR-0021](0021-alertas-de-dependabot-sin-actualizaciones-automaticas.md)

## Contexto

El proyecto se despliega en AWS con contenedores (ECS o Kubernetes), pero no existían imágenes: solo
un `compose.dev.yml` con PostgreSQL para desarrollo. Tampoco había un perfil Spring para probar en
la nube antes de producción.

Restricciones que condicionan la decisión:

- Java 25 y Spring Boot 4; el artefacto **no** fija perfil (ADR-0015), así que la misma imagen debe
  servir para staging y producción.
- La SPA recibe su configuración en runtime desde `config.json` (ADR-0016): no se recompila por
  entorno.
- La configuración obligatoria de despliegue ya se valida al arrancar con `@Value` y una excepción
  si falta (ADR-0016).
- El backend expone `/actuator/health/{liveness,readiness}` en el mismo puerto de la aplicación
  (8080) y ya tiene apagado ordenado con SIGTERM.

## Decisión

«Publicamos dos imágenes OCI multi-stage, seguras y mínimas —API Spring Boot y SPA servida por
Nginx— que no hornean el entorno, y añadimos el perfil Spring `staging` como espejo estricto de
`prod` con logs `INFO`.»

Detalle:

- **Backend:** build con `eclipse-temurin:25-jdk-jammy` y el wrapper de Gradle; runtime
  `eclipse-temurin:25-jre-alpine`, usuario de sistema `10001`, `ENTRYPOINT` que hace `exec java`
  (SIGTERM directo al JVM) y `HEALTHCHECK` contra `/actuator/health/liveness`.
- **Frontend:** build con `node:22-alpine` y `pnpm install --frozen-lockfile`; runtime
  `nginxinc/nginx-unprivileged:alpine` (uid 101, puerto 8080). Un script del
  `docker-entrypoint.d` genera `config.json` desde `API_URL` y `REGISTRATION_ENABLED` al arrancar.
- **Contexto mínimo:** `.dockerignore` en modo allowlist en ambos proyectos; `.env`, `.git`,
  `terraform/`, `node_modules`, `dist` y la suite E2E nunca entran al build.
- **Perfil `staging`:** mismas propiedades obligatorias que `prod` (`DB_URL`, `REMEMBER_ME_KEY`,
  CORS y S3), `ddl-auto: validate`, changelog maestro sin seed y cookies `Secure`. Solo cambia el
  nivel de logs (`root: INFO`). `APP_AUTH_REGISTRATION_ENABLED` queda en `false` por defecto.
- **Validador:** `ProdConfigValidator` pasa a llamarse `DeploymentConfigValidator` y se activa con
  `@Profile({"prod", "staging"})`.
- **Versión:** la imagen acepta `APP_VERSION` porque `.git` no está en el contexto; sin él,
  `bootJar` usaría `0.0.0-SNAPSHOT`.

## Alternativas consideradas

| Alternativa | Pros | Contras | Por qué no |
|-------------|------|---------|------------|
| Distroless para el backend | Superficie mínima, sin shell | Sin shell ni `wget`: imposible el `HEALTHCHECK` del contenedor y difícil diagnosticar | El HEALTHCHECK es requisito operativo; Alpine mantiene ambas cosas |
| Jib o Buildpacks | No hay que mantener Dockerfile | Menos control del usuario, del healthcheck y de las capas; otra herramienta | El Dockerfile explícito es más simple de auditar |
| Una sola imagen backend + SPA | Un solo despliegue | Acopla el escalado estático con el de la API y obliga a Nginx delante de Tomcat | Escalados distintos y ya hay dos artefactos |
| Nginx como root en el puerto 80 | Configuración clásica | Contradice el requisito de usuario no root | `nginx-unprivileged` resuelve ambas cosas |
| Hornear `config.json` por entorno | Imagen inmutable por entorno | Rompe ADR-0016: habría una imagen por entorno | El runtime config ya está decidido |
| Staging con defaults de `dev` | Arranca sin secretos | Un origen de localhost y un bucket de dev en internet rompen la SPA en silencio | Staging debe parecerse a prod |

## Consecuencias

- **Positivas:** la misma imagen se promueve de staging a prod solo cambiando variables; no root en
  ambos contenedores; healthchecks reales; builds reproducibles con lockfile y Gradle fijado por
  wrapper; el error de configuración se detecta al arrancar, no al usarla.
- **Negativas / deuda asumida:**
  - El `.dockerignore` es allowlist: un archivo de build nuevo en la raíz o en `frontend/` hay que
    añadirlo explícitamente.
  - El cache mount de Gradle/pnpm requiere BuildKit (por defecto en Docker moderno).
  - El contenedor de la SPA escucha en **8080**, no en 80: el target group de AWS debe usar 8080.
  - No hay publicación en ECR ni workflow de CI de imágenes todavía; se construyen a mano con
    `make images`.
  - Actuator sigue en el puerto 8080 de la aplicación. Moverlo a un puerto de management separado
    queda como mejora futura de hardening.
- **Neutras:** staging no crea infraestructura propia (Terraform de staging sigue fuera de alcance);
  el compose de despliegue tampoco existe aún.

## Referencias

- [`Dockerfile`](../../Dockerfile) y [`frontend/Dockerfile`](../../frontend/Dockerfile)
- [`docs/operations/deployment.md`](../operations/deployment.md) — build, variables y health checks
- [`docs/architecture.md`](../architecture.md) — perfiles y decisiones

# Deployment — BodegaTech

> Si algo está fallando, no empieces aquí: usa [`../RUNBOOK.md`](../RUNBOOK.md). Este documento
> describe el camino feliz; el runbook cubre los incidentes.

## Prerequisitos

- Docker y Docker Compose instalados
- Java 25
- Node.js 22+ con pnpm 10.30.3+

## Desarrollo local

```bash
# 1. Crear variables de entorno locales (solo perfil dev)
cp .env.example .env

# 2. Levantar base de datos
docker compose -f compose.dev.yml up -d

# 3. Backend
./gradlew bootRun
# La tarea activa el perfil 'dev': Liquibase aplica migraciones, Hibernate valida esquema

# 4. Frontend (en otra terminal)
cd frontend
pnpm start
```

`.env` solo lo importa `application-dev.yml`. En producción no se lee ningún `.env`:
las variables se inyectan desde el entorno del despliegue o un secret manager.

### Sesión persistente (solo dev)

La sesión vive en memoria de Tomcat, así que un reinicio del backend la pierde. En `dev`
Tomcat la serializa en `.sessions/SESSIONS.ser` al apagar y la recupera al arrancar, de modo
que basta con refrescar el navegador para seguir dentro. Se controla con:

| Variable | Default en `dev` | Efecto |
|----------|------------------|--------|
| `SESSION_PERSISTENT` | `true` | Activa o desactiva la persistencia de sesiones |
| `SESSION_STORE_DIR` | `<raíz>/.sessions` | Directorio del fichero de sesiones |

- Solo funciona con **apagado ordenado** (`Ctrl+C`, `SIGTERM`); un `kill -9` no alcanza a
  escribir el fichero y las sesiones se pierden.
- El fichero contiene los `SecurityContext` serializados: no se versiona (está en
  `.gitignore`) ni se comparte entre máquinas.
- Para forzar que todos vuelvan a iniciar sesión: parar el backend y `rm -rf .sessions`.
- En `prod`/`staging` sigue deshabilitado: allí la continuidad la da el remember-me
  ([ADR-0010](adr/0010-autenticacion-con-sesion-http-only.md)). Decisión en
  [ADR-0028](adr/0028-persistencia-de-sesiones-de-tomcat-en-desarrollo.md).
- La suite E2E arranca con `SESSION_PERSISTENT=false` para no reutilizar sesiones de `dev`.

### Datos de ejemplo (solo dev)

El perfil `dev` usa `db/changelog-dev.yaml` (maestro + seed). Para recargarlos desde cero,
`make seed` recrea el volumen de PostgreSQL y arranca el backend. `db.changelog-master.yaml` no
incluye el seed, así que `test` y `prod` nunca reciben datos de ejemplo. Detalle en
[ADR-0015](adr/0015-datos-semilla-solo-en-desarrollo.md).

## Build de producción

### Backend
```bash
docker compose -f compose.dev.yml up -d   # BD requerida para validación
./gradlew clean build      # incluye tests
# JAR → build/libs/bodegatech-*.jar
```

### Frontend
```bash
cd frontend
pnpm build
# Artefacto → frontend/dist/bodegatech-ui/
```

El build de producción incrusta `environment.prod.ts` como **fallback**. La configuración real se
inyecta en runtime desde variables de entorno:

```bash
API_URL=https://api.bodegatech.com/api REGISTRATION_ENABLED=false \
  ./scripts/frontend-config.sh
# o, desde la raíz: make config-frontend

# Escribe frontend/dist/bodegatech-ui/browser/config.json:
# { "apiUrl": "...", "registrationEnabled": false }
```

`config.json` debe servirse junto a `index.html` y con `Cache-Control: no-cache`. Si falta o trae
valores vacíos, la SPA usa los del build. El mismo artefacto sirve para cualquier entorno cambiando
solo ese archivo (ADR-0016).

## Imágenes de contenedor

Hay dos imágenes, una por artefacto. Ninguna hornea el entorno: la misma imagen se promueve de
staging a producción cambiando solo variables.

| Imagen | Dockerfile | Base | Puerto | Usuario |
|---|---|---|---|---|
| API | `Dockerfile` | `eclipse-temurin:25-jre-alpine` | `8080` API + `8081` management | `10001` |
| SPA | `frontend/Dockerfile` | `nginxinc/nginx-unprivileged:alpine` | `8080` | `101` |

```bash
# Construcción local (no requiere BD: bootJar no ejecuta tests)
make images                             # ambas, tag local
make image-backend IMAGE_TAG=v1.2.3     # APP_VERSION desde el último tag de git
make image-frontend IMAGE_TAG=v1.2.3

# Equivalente con docker directo
docker build --build-arg APP_VERSION=$(git describe --tags --abbrev=0 | sed 's/^v//') \
  -t bodegatech-backend:v1.2.3 .
docker build -t bodegatech-frontend:v1.2.3 frontend
```

- **Backend:** el perfil entra por `SPRING_PROFILES_ACTIVE=staging|prod`; sin perfil el contenedor
  no arranca (no hay datasource). `APP_VERSION` existe porque `.git` queda fuera del contexto
  (`.dockerignore`); sin él la versión sería `0.0.0-SNAPSHOT`.
- **SPA:** `API_URL` es obligatoria al arrancar y el entrypoint escribe `/config.json`. Si falta, el
  contenedor no arranca: es preferible a servir una SPA apuntando a `localhost`.
  `REGISTRATION_ENABLED` es opcional (`false` por defecto).
- **Puerto:** la SPA escucha en `8080`, no en `80`. El target group o ingress debe usar `8080`.
- **Management:** Actuator escucha en `8081` (`MANAGEMENT_PORT`). Dentro del contenedor se bindea
  a `0.0.0.0` (`MANAGEMENT_ADDRESS`) para que un scraper del mismo pod/VPC lo alcance, pero el
  puerto **no se publica**: en Docker usa `-p 8080:8080` sin `8081`, y en ECS/Kubernetes no lo
  expongas fuera.
- **Health checks:** el `HEALTHCHECK` de Docker usa `liveness`; readiness queda para Kubernetes y
  el balanceador. Ver [Health checks — Actuator](#health-checks--actuator).
- **Apagado:** el `ENTRYPOINT` hace `exec java`, así que `SIGTERM` llega a la JVM y aplica el
  apagado ordenado descrito más abajo.

## Releases y versión

La versión del backend se deriva del último tag de Git (`git describe --tags --abbrev=0`); si no
hay tags, usa `0.0.0-SNAPSHOT`. El CI hace checkout con `fetch-depth: 0` para que los tags estén
disponibles.

Al mergear `develop` en `main`, `.github/workflows/release.yml` ejecuta semantic-release y crea:

- el tag `vX.Y.Z` según los Conventional Commits;
- la GitHub Release con las notas generadas.

No se edita la versión a mano. El proceso está en
[`CONTRIBUTING.md` → Releases](../CONTRIBUTING.md#-releases).

## Variables de entorno — perfiles `prod` y `staging`

Los perfiles `prod` y `staging` usan el mismo changelog maestro (sin datos de ejemplo) y las mismas
variables obligatorias. La única diferencia es el nivel de logs: `root: WARN` en `prod` y
`root: INFO` en `staging`. `APP_AUTH_REGISTRATION_ENABLED` es `false` por defecto en ambos.

El perfil `prod` usa `ddl-auto: validate` (Hibernate solo valida, no modifica). Liquibase gestiona el esquema. Requiere estas variables:

| Variable | Obligatoria / default | Descripción |
|----------|----------------------|-------------|
| `DB_URL` | Obligatoria | JDBC URL de PostgreSQL |
| `DB_USER` | Obligatoria | Usuario de la BD |
| `DB_PASSWORD` | Obligatoria / secreta | Contraseña de la BD |
| `SERVER_PORT` | `8080` | Puerto del servidor |
| `MANAGEMENT_PORT` | `8081` | Puerto de Actuator (health y métricas). Interno: no publicar |
| `MANAGEMENT_ADDRESS` | `127.0.0.1` | Interfaz de Actuator; el `Dockerfile` la fija en `0.0.0.0` sin mapear el puerto |
| `API_KEY` | Obligatoria, no vacía / secreta | Secreto para callbacks internos de Lambda. La app no arranca si está vacía |
| `REMEMBER_ME_KEY` | Obligatoria / secreta | Firma los tokens de remember-me. Sin default en prod |
| `REMEMBER_ME_VALIDITY_DAYS` | `30` | Días de validez del token persistente |
| `REMEMBER_ME_SECURE_COOKIE` | `true` | Cookie remember-me con `Secure` |
| `REMEMBER_ME_COOKIE_NAME` | `BODEGATECH_REMEMBER_ME` | Nombre de la cookie persistente |
| `SESSION_TIMEOUT` | `8h` | Inactividad máxima de la sesión |
| `SESSION_COOKIE_NAME` | `BODEGATECH_SESSION` | Nombre de la cookie de sesión |
| `SESSION_COOKIE_SECURE` | `true` | Cookie de sesión con `Secure` (requiere HTTPS) |
| `SESSION_COOKIE_SAME_SITE` | `lax` | `none` solo si frontend y API están en sitios distintos |
| `CSRF_COOKIE_DOMAIN` | Vacío | `.bodegatech.com` si la SPA y la API están en subdominios distintos |
| `SERVER_SERVLET_SESSION_COOKIE_DOMAIN` | Vacío | Dominio opcional de la cookie de sesión |
| `APP_AUTH_REGISTRATION_ENABLED` | `false` | Registro público deshabilitado en prod |
| `APP_AUTH_MAX_FAILED_ATTEMPTS` | `5` | Intentos fallidos por cuenta antes de exigir una espera (`429`) |
| `APP_AUTH_LOCKOUT_MINUTES` | `15` | Ventana en minutos del contador de fallos por cuenta |
| `APP_ADMIN_BOOTSTRAP_ENABLED` | `false` | `true` solo durante la creación inicial del admin |
| `APP_ADMIN_NAME` | `Administrador` | Nombre del admin inicial |
| `APP_ADMIN_EMAIL` | Solo si bootstrap | Email del admin inicial |
| `APP_ADMIN_PASSWORD` | Solo si bootstrap / secreta | Contraseña del admin inicial; retirar tras el primer arranque |
| `CORS_ALLOWED_ORIGINS` | Obligatoria | Origen(es) permitidos; en prod usar el dominio real. La app no arranca si falta |
| `CORS_ALLOWED_METHODS` | `GET,POST,PUT,DELETE,PATCH,OPTIONS` | Métodos permitidos |
| `CORS_ALLOWED_HEADERS` | `*` | Headers permitidos (`X-XSRF-TOKEN` debe estar cubierto) |
| `CORS_ALLOW_CREDENTIALS` | `true` | Necesario para cookies |
| `CORS_MAX_AGE` | `3600` | Caché del preflight |
| `RATE_LIMIT_ENABLED` | `true` | Límite por IP en login/registro; `false` lo desactiva sin recompilar (requiere reiniciar) |
| `RATE_LIMIT_LOGIN_PER_MINUTE` | `10` | Peticiones por minuto y por IP en `POST /api/auth/login` |
| `RATE_LIMIT_REGISTER_PER_MINUTE` | `5` | Peticiones por minuto y por IP en `POST /api/auth/register` |
| `RATE_LIMIT_CLIENT_IP_HEADER` | Vacío | Header del proxy con la IP real; en prod/staging con Cloudflare, `CF-Connecting-IP` |
| `AWS_S3_BUCKET_NAME` | Obligatoria | Bucket de imágenes. Sin default en prod |
| `AWS_S3_PUBLIC_URL` | Obligatoria | URL pública/CDN de las imágenes. Sin default en prod |
| `DB_POOL_SIZE` | `10` | Conexiones máximas del pool Hikari |
| `DB_POOL_MIN_IDLE` | `5` | Conexiones mínimas inactivas del pool |
| `DB_POOL_TIMEOUT` | `30000` | Timeout para obtener conexión, en milisegundos |

Activar perfil: `SPRING_PROFILES_ACTIVE=prod java -jar bodegatech.jar` (o
`--spring.profiles.active=prod`). En staging, `SPRING_PROFILES_ACTIVE=staging` con las mismas
variables. El artefacto **no** activa ningún perfil: sin esta variable arranca sin configuración de
datasource y falla. Nunca se despliega con el perfil `dev`.

### Credenciales AWS

`AWS_ACCESS_KEY_ID` y `AWS_SECRET_ACCESS_KEY` son **opcionales**. Si están vacías, el SDK usa
`DefaultCredentialsProvider` (rol IAM de la instancia, tarea ECS/EKS, perfil local o variables
estándar). En AWS lo recomendado es no definir claves estáticas y dar permisos S3 al rol.

### Autenticación y cookies

- La sesión usa una cookie `HttpOnly` llamada `BODEGATECH_SESSION`, con `SameSite=Lax` y
  `Secure` en producción. Requiere HTTPS.
- El “mantener sesión iniciada” usa una segunda cookie `HttpOnly` y un token persistente en la
  tabla `persistent_logins`. El token rota en cada uso y se revoca con el logout.
- Si el frontend y la API están en dominios distintos, hay que configurar
  `SameSite=None; Secure` y CORS con credenciales. Es más simple servirlos bajo el mismo origen
  con un reverse proxy (`/api` → backend).
- Sin una tabla de sesiones compartida, un reinicio del backend cierra las sesiones activas;
  los usuarios con remember-me vuelven a entrar automáticamente (en `dev` la sesión se persiste
  en `.sessions/`, ver «Sesión persistente (solo dev)»). Para varias instancias o
  sesiones persistentes, añadir Spring Session JDBC sobre PostgreSQL.
- La revocación de sesiones al desactivar un usuario usa `SessionRegistry`, que es por
  instancia. Con varias instancias, Spring Session JDBC/Redis es obligatorio para revocar
  en todas.
- El **rate limiting** (`RATE_LIMIT_*`) y el contador de fallos por cuenta
  (`APP_AUTH_*`) viven en memoria y son **por instancia** (ADR-0032). Sirven para el
  despliegue actual de una instancia; si se escala horizontalmente, el estado debe
  compartirse (Redis u otro almacén). Detrás del túnel, configurar
  `RATE_LIMIT_CLIENT_IP_HEADER=CF-Connecting-IP` para contar por cliente y no por proxy.
- El primer `ADMIN` se crea con `APP_ADMIN_BOOTSTRAP_ENABLED=true` y las variables
  `APP_ADMIN_*`; el bootstrap es idempotente y no actualiza la contraseña si el admin ya existe.

## Docker Compose

El `compose.dev.yml` en la raíz levanta PostgreSQL 16 para desarrollo. Las credenciales y el puerto se leen de `.env` (`DB_NAME`, `DB_USER`, `DB_PASSWORD`, `DB_PORT`). Verificar que el puerto 5432 no esté ocupado antes de correr.

## Health checks — Actuator

El backend expone los probes estándar de Spring Boot Actuator en el **puerto de management** (`8081`), separado del de la API. No usan el envelope `ApiResponse`: devuelven el formato estándar de Actuator.

| Endpoint | Significado | Códigos |
|---|---|---|
| `GET /actuator/health` | Salud agregada (liveness + readiness) | `200` UP, `503` DOWN |
| `GET /actuator/health/liveness` | El proceso está vivo; no depende de la BD | `200` UP, `503` DOWN |
| `GET /actuator/health/readiness` | Listo para tráfico; incluye `readinessState` + `db` | `200` UP, `503` DOWN |
| `GET /actuator/prometheus` | Métricas en formato Prometheus (scrape) | `200` texto |

```bash
curl -i http://localhost:8081/actuator/health
curl -i http://localhost:8081/actuator/health/readiness
```

Las métricas están en `curl -s http://localhost:8081/actuator/prometheus`. El *scrape* lo hará
Prometheus (paso posterior) con:

```yaml
scrape_configs:
  - job_name: bodegatech
    static_configs:
      - targets: ["localhost:8081"]
```

Se exponen `health`, `metrics` y `prometheus` (`management.endpoints.web.exposure.include`). `env`, `configprops`, `beans`, etc. no están disponibles. `show-details` es `never` por defecto y `always` en el perfil `dev`.

En `:8080` esos paths devuelven **404**: es intencional. Mantener Actuator fuera del puerto
público evita que las métricas queden expuestas cuando se añada `prometheus`. En local escucha en
`127.0.0.1`; en el contenedor, en `0.0.0.0` sin publicar el puerto.

Los endpoints de Actuator (health y prometheus) se documentan en Swagger UI (`/swagger-ui.html`) bajo la etiqueta **Observabilidad**; se declaran explícitamente en `OpenApiConfig` porque SpringDoc no escanea Actuator. Cada operación declara su propio `server` con el puerto de management para que «Try it out» funcione.

En `dev`, `CORS_ALLOWED_ORIGINS` incluye el origen de Swagger (`http://localhost:8080`) para que
el navegador pueda leer las respuestas de `:8081`; el CORS lo aplica Spring Security, no Actuator.
En `staging`/`prod` ese origen no se añade y el puerto no se publica.

### Docker `HEALTHCHECK`

El `Dockerfile` usa liveness, no readiness: un fallo temporal de PostgreSQL no debe provocar que
Docker/ECS reinicie el contenedor.

```dockerfile
HEALTHCHECK --interval=30s --timeout=5s --start-period=60s --retries=3 \
  CMD wget -qO- http://127.0.0.1:8081/actuator/health/liveness >/dev/null || exit 1
```

### Kubernetes

```yaml
livenessProbe:
  httpGet:
    path: /actuator/health/liveness
    port: 8081
  initialDelaySeconds: 30
  periodSeconds: 10
readinessProbe:
  httpGet:
    path: /actuator/health/readiness
    port: 8081
  initialDelaySeconds: 20
  periodSeconds: 10
```

`readiness` devuelve `503` durante el arranque (migraciones de Liquibase) o si PostgreSQL no responde; `liveness` sigue en `200` mientras el proceso esté vivo, para no reiniciar el contenedor por una caída de la BD.

### Apagado ordenado (graceful shutdown)

`server.shutdown: graceful` y `spring.lifecycle.timeout-per-shutdown-phase: 30s` (en
`application.yml`) hacen que, al recibir `SIGTERM`, el backend:

1. marque `readiness` como `REFUSING_TRAFFIC` para que el balanceador deje de enviar tráfico;
2. cierre el puerto y deje de aceptar conexiones nuevas;
3. espere a las peticiones en curso, como máximo 30 s;
4. cierre JPA y el pool de Hikari y termine.

Pasado el margen, el proceso termina igual: el timeout es una red de seguridad, no una espera
infinita. Un `kill -TERM` devuelve **143** (128 + señal 15), que es lo esperado, no un fallo. No
cubre trabajos de fondo (hoy no hay) ni conserva las sesiones en memoria: la continuidad la da
el remember-me.

## Logs

- **`dev`:** la consola mantiene el patrón con color y, además, se escribe
  `logs/bodegatech.json` (JSON `logstash`, rotación de 10 MB y 7 días). Ese archivo es el que
  consume Alloy para enviarlo a Loki. La ruta se cambia con `LOG_FILE`.
- **`staging` / `prod`:** el log sale en **JSON** por stdout; el runtime del contenedor lo captura.
  No se escribe archivo.
- El encoder estructurado se declara explícitamente en `logback-spring.xml` porque la
  configuración de logback es propia: `logging.structured.format.console` por sí solo no aplica.
  Ese valor **sí** se declara en `application-staging.yml` y `application-prod.yml` porque Spring
  Boot publica `CONSOLE_LOG_STRUCTURED_FORMAT` vacío y Logback no aplica el default `:-logstash`
  sobre una propiedad presente pero vacía.
- Cada línea incluye el `requestId` del MDC (cabecera `X-Request-Id`).

## Observabilidad local (opcional)

El stack de Prometheus, Alertmanager, Loki, Alloy y Grafana vive en `observability/` como
**proyecto de Compose independiente**. No forma parte de `compose.dev.yml`: la app funciona sin
él y `make reset` no borra su histórico.

```bash
make backend-obs   # backend con Actuator en 0.0.0.0:8081 y logs JSON
make obs-up        # Grafana en http://localhost:3000 y Mailpit en http://localhost:8025
```

Detalle, comandos y límites: [`observability/README.md`](../observability/README.md). En un
servidor real, Prometheus y Grafana van fuera del contenedor de la app y el puerto 8081 no se
publica.

## Tests con Testcontainers

Los tests de integración del backend usan Testcontainers (PostgreSQL). Requieren Docker corriendo. Si Docker no está disponible, los tests fallan con error de conexión, no de compilación.

```bash
# Solo tests, sin build completo
./gradlew test

# Reporte de cobertura JaCoCo
./gradlew jacocoTestReport
# → build/reports/jacoco/test/html/index.html
```

## CI — GitHub Actions

### Frontend CI (`frontend-ci.yml`)

Se activa automáticamente en:
- **Push** a `main` y `develop` (si hay cambios en `frontend/`)
- **Pull Request** a `main` y `develop` (siempre, sin filtro de rutas)

El flujo de trabajo es de ramas cortas (`feat/…`, `fix/…`) con PR a `develop`, y solo `develop` se
promueve a `main` mediante PR; ver [`../CONTRIBUTING.md`](../CONTRIBUTING.md).

**Pasos del workflow:**
1. Checkout del código
2. Setup pnpm 10.30.3 + Node.js 22
3. `pnpm install --frozen-lockfile` — descarga dependencias (lockfile es inmutable en CI)
4. `pnpm lint` — ESLint
5. `pnpm format:check` — Prettier
6. `pnpm build` — lint + build producción (mismo orden que local)
7. `pnpm test:coverage` — tests unitarios + cobertura y umbral de Vitest
8. Upload a Codecov (OIDC, flag `frontend`)

**Implicación para agentes:**
- Si cambias `frontend/package.json`, **debes actualizar `frontend/pnpm-lock.yaml`** o el CI falla en step 3
- El lint falla el build (`pnpm build = ng lint && ng build`) — no hay segunda oportunidad

### Frontend E2E (`frontend-e2e.yml`)

Se activa en:
- **Schedule** diario a las 03:00 UTC
- **`workflow_dispatch`** (manual)
- **Pull Request** con la label `run-e2e` (no corre en PRs normales)

**Pasos del workflow:**
1. Checkout del código
2. Setup pnpm 10.30.3 + Node.js 22
3. `pnpm install --frozen-lockfile`
4. Caché de `~/.cache/ms-playwright` + `playwright install --with-deps chromium`
5. Setup Java 25 (Temurin) con caché de Gradle
6. `./scripts/e2e.sh` — levanta PostgreSQL E2E y el backend, y ejecuta Playwright
7. En fallo, sube `playwright-report/`, `test-results/` y el log del backend

El contenedor de PostgreSQL es efímero: se crea al iniciar el job y se destruye con el
runner, así que cada corrida empieza con el seed limpio. El workflow se promueve a
check obligatorio cuando la suite mantenga <2% de fallos en ~20 ejecuciones; ver
[`adr/0019`](adr/0019-pruebas-e2e-playwright.md).

### Backend CI (`backend-ci.yml`)

Se activa en push/PR a `main` y `develop` cuando cambian `src/main/**`, `src/test/**`, `build.gradle`, `settings.gradle`, `gradle/**` o el propio workflow. En pull requests corre siempre, sin filtro de rutas.

**Pasos del workflow:**
1. Checkout del código
2. Setup Java 25 (Temurin) con caché de Gradle
3. `./gradlew test jacocoTestReport jacocoTestCoverageVerification --no-daemon`
4. Upload a Codecov (OIDC, flag `backend`, `jacocoTestReport.xml`)
5. Subida de reportes de tests y JaCoCo como artefacto

La cobertura se publica en Codecov con OIDC (`id-token: write`), sin `CODECOV_TOKEN`. El
repositorio debe tener instalada la GitHub App de Codecov; ver [`adr/0017`](adr/0017-publicacion-de-cobertura-en-codecov.md).

Testcontainers usa el Docker del runner de GitHub Actions; no hace falta `docker compose`.

### Dependabot alerts (`dependabot-status.yml`)

Se activa en:
- **Schedule** diario a las 06:00 UTC
- **Push** a `main` (refresca tras cada merge desde `develop`)
- **`workflow_dispatch`** (manual)

No hace checkout ni instala nada: solo consulta la API de Dependabot alerts con el
`GITHUB_TOKEN` (`permissions: vulnerability-alerts: read`) y cuenta las alertas **critical/high**
abiertas. Si hay al menos una, el job falla y el badge del README se pone rojo; las alertas
medium/low no lo afectan.

- No es un check obligatorio de branch protection: es informativo.
- En repo público no consume minutos facturables; el job tarda segundos.
- El badge refleja el resultado de la última ejecución, no datos en vivo.
- La decisión de usar solo alerts está en [`adr/0021`](adr/0021-alertas-de-dependabot-sin-actualizaciones-automaticas.md).

## Seguridad de dependencias

El repositorio usa **solo Dependabot alerts**: avisa de vulnerabilidades conocidas en la pestaña
*Security and quality* y por notificación, pero **no abre PRs**. No hay
*Dependabot security updates* ni *version updates*, y no existe `.github/dependabot.yml`; ver
[`adr/0021`](adr/0021-alertas-de-dependabot-sin-actualizaciones-automaticas.md).

Los *security updates* están apagados a propósito: siempre abren PRs contra la rama por defecto
(`main`) y el guard `only-from-develop` los rechazaría. Las correcciones se hacen a mano en
`develop` y siguen el flujo normal de PR.

Alcance actual:

- Solo se escanea la rama por defecto (`main`); lo que exista únicamente en `develop` no avisa
  hasta el merge.
- Frontend: cobertura de dependencias directas y transitivas gracias a `frontend/pnpm-lock.yaml`.
- Backend: solo dependencias directas de `build.gradle`. Las transitivas de Spring Boot requieren
  habilitar *automatic dependency submission* (Settings → Code security) o una acción de
  `dependency-submission` en `backend-ci.yml`.

Las preferencias de notificación (email inmediato solo para *critical*/*high*, digest semanal o
desactivado) se configuran por persona en `github.com/settings/notifications`; no son configuración
del repositorio.


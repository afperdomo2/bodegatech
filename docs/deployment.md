# Deployment — BodegaTech

> Si algo está fallando, no empieces aquí: usa [`../RUNBOOK.md`](../RUNBOOK.md). Este documento
> describe el camino feliz; el runbook cubre los incidentes.

## Prerequisitos

- Docker y Docker Compose instalados
- Java 25
- Node.js 22+ con pnpm 10.30.3+

## Desarrollo local

```bash
# 1. Crear variables de entorno locales
cp .env.example .env

# 2. Levantar base de datos
docker compose -f compose.dev.yml up -d

# 3. Backend
./gradlew bootRun
# Activa perfil 'dev' por defecto: Liquibase aplica migraciones, Hibernate valida esquema

# 4. Frontend (en otra terminal)
cd frontend
pnpm start
```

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

## Releases y versión

La versión del backend se deriva del último tag de Git (`git describe --tags --abbrev=0`); si no
hay tags, usa `0.0.0-SNAPSHOT`. El CI hace checkout con `fetch-depth: 0` para que los tags estén
disponibles.

Al mergear `develop` en `main`, `.github/workflows/release.yml` ejecuta semantic-release y crea:

- el tag `vX.Y.Z` según los Conventional Commits;
- la GitHub Release con las notas generadas.

No se edita la versión a mano. El proceso está en
[`CONTRIBUTING.md` → Releases](../CONTRIBUTING.md#-releases).

## Variables de entorno — perfil `prod`

El perfil `prod` usa `ddl-auto: validate` (Hibernate solo valida, no modifica). Liquibase gestiona el esquema. Requiere estas variables:

| Variable | Descripción |
|----------|-------------|
| `DB_URL` | JDBC URL de PostgreSQL |
| `DB_USER` | Usuario de la BD |
| `DB_PASSWORD` | Contraseña de la BD |
| `SERVER_PORT` | Puerto del servidor (ej: `8080`) |

Activar perfil: `java -jar bodegatech.jar --spring.profiles.active=prod`

## Docker Compose

El `compose.dev.yml` en la raíz levanta PostgreSQL 16 para desarrollo. Las credenciales y el puerto se leen de `.env` (`DB_NAME`, `DB_USER`, `DB_PASSWORD`, `DB_PORT`). Verificar que el puerto 5432 no esté ocupado antes de correr.

## Health checks — Actuator

El backend expone los probes estándar de Spring Boot Actuator en el mismo puerto de la aplicación (`8080`). No usan el envelope `ApiResponse`: devuelven el formato estándar de Actuator.

| Endpoint | Significado | Códigos |
|---|---|---|
| `GET /actuator/health` | Salud agregada (liveness + readiness) | `200` UP, `503` DOWN |
| `GET /actuator/health/liveness` | El proceso está vivo; no depende de la BD | `200` UP, `503` DOWN |
| `GET /actuator/health/readiness` | Listo para tráfico; incluye `readinessState` + `db` | `200` UP, `503` DOWN |

```bash
curl -i http://localhost:8080/actuator/health
curl -i http://localhost:8080/actuator/health/readiness
```

Solo `health` está expuesto (`management.endpoints.web.exposure.include: health`). `env`, `configprops`, `beans`, etc. no están disponibles. `show-details` es `never` por defecto y `always` en el perfil `dev`.

Los tres endpoints se documentan en Swagger UI (`/swagger-ui.html`) bajo la etiqueta **Observabilidad**; se declaran explícitamente en `OpenApiConfig` porque SpringDoc no escanea Actuator.

### Docker `HEALTHCHECK`

```dockerfile
HEALTHCHECK --interval=30s --timeout=3s --start-period=40s --retries=3 \
  CMD wget -qO- http://localhost:8080/actuator/health/readiness || exit 1
```

### Kubernetes

```yaml
livenessProbe:
  httpGet:
    path: /actuator/health/liveness
    port: 8080
  initialDelaySeconds: 30
  periodSeconds: 10
readinessProbe:
  httpGet:
    path: /actuator/health/readiness
    port: 8080
  initialDelaySeconds: 20
  periodSeconds: 10
```

`readiness` devuelve `503` durante el arranque (migraciones de Liquibase) o si PostgreSQL no responde; `liveness` sigue en `200` mientras el proceso esté vivo, para no reiniciar el contenedor por una caída de la BD.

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
5. `pnpm build` — lint + build producción (mismo orden que local)
6. `pnpm test` — tests unitarios

**Implicación para agentes:**
- Si cambias `frontend/package.json`, **debes actualizar `frontend/pnpm-lock.yaml`** o el CI falla en step 3
- El lint falla el build (`pnpm build = ng lint && ng build`) — no hay segunda oportunidad

### Backend CI (`backend-ci.yml`)

Se activa en push/PR a `main` y `develop` cuando cambian `src/main/**`, `src/test/**`, `build.gradle`, `settings.gradle`, `gradle/**` o el propio workflow. En pull requests corre siempre, sin filtro de rutas.

**Pasos del workflow:**
1. Checkout del código
2. Setup Java 25 (Temurin) con caché de Gradle
3. `./gradlew test jacocoTestReport jacocoTestCoverageVerification --no-daemon`
4. Subida de reportes de tests y JaCoCo como artefacto

Testcontainers usa el Docker del runner de GitHub Actions; no hace falta `docker compose`.


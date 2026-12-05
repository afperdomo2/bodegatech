# 🏪 BodegaTech

[![Backend CI](https://github.com/afperdomo2/bodegatech/actions/workflows/backend-ci.yml/badge.svg)](https://github.com/afperdomo2/bodegatech/actions/workflows/backend-ci.yml)
[![Frontend CI](https://github.com/afperdomo2/bodegatech/actions/workflows/frontend-ci.yml/badge.svg)](https://github.com/afperdomo2/bodegatech/actions/workflows/frontend-ci.yml)
[![Frontend E2E](https://github.com/afperdomo2/bodegatech/actions/workflows/frontend-e2e.yml/badge.svg)](https://github.com/afperdomo2/bodegatech/actions/workflows/frontend-e2e.yml)
[![Secret scan](https://github.com/afperdomo2/bodegatech/actions/workflows/secrets.yml/badge.svg)](https://github.com/afperdomo2/bodegatech/actions/workflows/secrets.yml)
[![Dependabot alerts](https://github.com/afperdomo2/bodegatech/actions/workflows/dependabot-status.yml/badge.svg)](https://github.com/afperdomo2/bodegatech/actions/workflows/dependabot-status.yml)
[![Cobertura backend](https://codecov.io/gh/afperdomo2/bodegatech/graph/badge.svg?flag=backend&precision=1)](https://app.codecov.io/gh/afperdomo2/bodegatech)
[![Cobertura frontend](https://codecov.io/gh/afperdomo2/bodegatech/graph/badge.svg?flag=frontend&precision=1)](https://app.codecov.io/gh/afperdomo2/bodegatech)
[![Release](https://img.shields.io/github/v/release/afperdomo2/bodegatech?display_name=tag&sort=semver)](https://github.com/afperdomo2/bodegatech/releases)
[![Licencia](https://img.shields.io/badge/license-PolyForm%20Noncommercial%201.0.0-blue)](LICENSE.md)

BodegaTech es una plataforma para gestionar bodega y almacén: **API REST** con Spring Boot 4 y Java 25, más una **SPA** con Angular 21.2 y Tailwind CSS v4.

- 📦 CRUD de productos, categorías, proveedores, bodegas y unidades de medida.
- 📊 Control de inventario y registro de movimientos (entradas y salidas).
- 🖼️ Imágenes de producto en S3 con presigned URLs y procesamiento asíncrono en Lambda.
- 🧩 Respuestas estandarizadas, errores RFC 9457 y health checks con Actuator.
- ☁️ Infraestructura AWS como código con Terraform.

---

## 📋 Tabla de contenidos

1. [Stack y versiones](#-stack-y-versiones)
2. [Requisitos previos](#-requisitos-previos)
3. [Capturas](#-capturas)
4. [Arquitectura y estructura](#-arquitectura-y-estructura)
5. [Cómo iniciar](#-cómo-iniciar)
6. [Entornos de ejecución](#-entornos-de-ejecución)
7. [Documentación de la API](#-documentación-de-la-api)
8. [Observabilidad — Health checks](#-observabilidad--health-checks)
9. [Frontend — BodegaTech UI](#-frontend--bodegatech-ui)
10. [Almacenamiento de imágenes — AWS S3](#-almacenamiento-de-imágenes--aws-s3)
11. [Terraform — Infraestructura AWS](#-terraform--infraestructura-aws)
12. [Testing](#-testing)
13. [Documentación interna](#-documentación-interna)
14. [Versiones y releases](#-versiones-y-releases)
15. [Contribuir](#-contribuir)
16. [Licencia](#-licencia)
17. [Autor](#-autor)

---

## 🧰 Stack y versiones

| Tecnología | Versión | Rol |
|---|---|---|
| Java | 25 | Lenguaje principal |
| Spring Boot | 4.0.5 | Framework principal |
| Spring Data JPA | (BOM Boot) | Persistencia / ORM — optimistic locking (`@Version`) |
| Spring Validation | (BOM Boot) | Validación de entrada |
| PostgreSQL | 16 | Base de datos relacional |
| Liquibase | (BOM Boot) | Migraciones del esquema |
| SpringDoc OpenAPI | 3.0.3 | Documentación Swagger |
| Lombok | (BOM Boot) | Reducción de boilerplate |
| MapStruct | 1.6.0 | Mapeo entidad ↔ DTO |
| JUnit 5 + Mockito | (BOM Boot) | Tests unitarios |
| Testcontainers | (BOM Boot) | Tests de integración con PostgreSQL real |
| Gradle | 9.x | Build del backend (wrapper incluido) |
| Angular | 21.2 | SPA con standalone components y signals |
| Tailwind CSS | v4 | Estilos del frontend |
| pnpm | 10.30.3 | Gestor de paquetes del frontend |

> **Nota:** SpringDoc 3.x es obligatorio con Spring Boot 4.x. La versión 2.x provoca `NoSuchMethodError`.

---

## ✅ Requisitos previos

| Herramienta | Versión | Para |
|---|---|---|
| Java | 25 | Backend (toolchain de Gradle) |
| Docker + Docker Compose | Reciente | PostgreSQL local y Testcontainers |
| Node.js | 22 (ver `.nvmrc`) | Frontend y skills del agente |
| pnpm | 10.30.3 | Frontend |
| Terraform | ≥ 1.11 | Infraestructura AWS (opcional) |
| Git | — | Control de versiones |

El wrapper `./gradlew` está incluido: no hace falta instalar Gradle por separado.

---

## 📸 Capturas

| | |
|---|---|
| ![Iniciar sesión](docs/images/ui/login.png) | ![Dashboard con KPIs de inventario](docs/images/ui/dashboard.png) |
| ![Catálogo de productos con filtros](docs/images/ui/products.png) | ![Edición de producto con imagen y SKU](docs/images/ui/product-form.png) |
| ![Inventario por bodega y alertas de stock](docs/images/ui/inventory.png) | ![Historial de movimientos de inventario](docs/images/ui/movements.png) |
| ![Registro de una entrada por compra](docs/images/ui/movement-register.png) | ![Reportes y analítica de inventario](docs/images/ui/reports.png) |
| ![Administración de usuarios y roles](docs/images/ui/users.png) | |

> Capturas de la SPA ejecutándose en local con el perfil `dev` y los datos de ejemplo. Viven en
> [`docs/images/ui`](docs/images/ui) y se pueden regenerar arrancando el frontend y repitiendo las rutas
> descritas en [Frontend — BodegaTech UI](#-frontend--bodegatech-ui).

---

## 🏗 Arquitectura y estructura

**Diagrama general** — el detalle de componentes y el flujo de imágenes están en
[`docs/architecture.md`](docs/architecture.md).

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/images/architecture-dark.png">
  <img alt="Arquitectura de BodegaTech: Angular y Spring Boot en local, PostgreSQL como fuente de verdad, y S3, SQS (con DLQ), Lambda, CloudWatch y SNS en AWS" src="docs/images/architecture.png">
</picture>

> El bucket de state de Terraform (`terraform/bootstrap/state`) queda fuera del diagrama: no
> participa del runtime. Se crea una sola vez; detalle en [`terraform/README.md`](terraform/README.md).
>
> El diagrama se genera con la skill `stack-diagram` desde
> [`docs/images/src/architecture.html`](docs/images/src/architecture.html): para cambiarlo, editar
> ese HTML y volver a renderizar.

El backend se organiza en tres zonas:

- **`module/`** — un paquete por dominio de negocio. Cada uno repite `controller / service / repository / entity / dto / mapper`.
- **`common/`** — piezas transversales: entidad base auditada, envelopes de respuesta, excepciones, generador de SKU.
- **`config/`** — configuración de JPA, OpenAPI, CORS y AWS.

El frontend sigue la misma filosofía: `features/` agrupa módulos lazy por funcionalidad, `core/` concentra servicios, modelos e interceptores, `shared/` los componentes reutilizables `bt-*` y `layout/` el armazón visual.

```text
bodegatech/
├── src/main/java/com/afperdomo/bodegatech/
│   ├── common/       # Entidad base, respuestas, excepciones, utilidades
│   ├── config/       # JPA, OpenAPI, CORS, AWS
│   └── module/       # Dominios: product, category, supplier, warehouse,
│                     # unit, inventory, inventorymovement
├── src/main/resources/
│   ├── application*.yml
│   └── db/changelog/ # Migraciones Liquibase
├── frontend/src/app/ # core · shared · layout · features
├── terraform/        # Infra AWS: bootstrap, módulo y entornos
├── docs/             # Documentación técnica detallada
├── compose.dev.yml
└── .env.example
```

---

## 🚀 Cómo iniciar

Entorno local completo en cuatro pasos, más un quinto opcional para AWS. Todos los comandos de backend se ejecutan **desde la raíz**; los de frontend, **dentro de `frontend/`**.

### 1. Clonar y crear el `.env`

```bash
git clone https://github.com/afperdomo2/bodegatech.git
cd bodegatech
cp .env.example .env
# Editar API_KEY: es obligatoria y la app no arranca si está vacía.
make env-check
```

El template solo lista lo que suele cambiar en local; el resto tiene default en
`application.yml`. Las credenciales AWS solo son necesarias para probar S3 de verdad. El contrato
completo está en [`docs/configuration.md`](docs/configuration.md).

### 2. Levantar PostgreSQL

```bash
docker compose -f compose.dev.yml up -d
```

`compose.dev.yml` exige `DB_NAME`, `DB_USER`, `DB_PASSWORD` y `DB_PORT` del `.env`. La base queda en `localhost:${DB_PORT}` (5432 por defecto) con persistencia en el volumen `postgres_data`.

### 3. Arrancar el backend

```bash
./gradlew bootRun
```

No necesitas instalar dependencias antes: el wrapper descarga Gradle si hace falta y `bootRun` resuelve las dependencias de ejecución automáticamente (quedan en la caché de Gradle, no en el proyecto). Opcionalmente, `./gradlew build -x test` compila y verifica sin ejecutar tests; las dependencias de test se descargan al correr `./gradlew test`.

La tarea `bootRun` activa el perfil `dev` (Liquibase aplica las migraciones y Hibernate valida el esquema). Para depurar con VS Code, usar la configuración **BodegaTech (dev)** de `.vscode/launch.json` (F5), que también define `SPRING_PROFILES_ACTIVE=dev`.

#### Datos de ejemplo (solo desarrollo)

El perfil `dev` aplica un seed con categorías, unidades, proveedores, bodegas, 12 productos,
stock y movimientos de los últimos 45 días. Se carga la primera vez que arrancas sobre una base
vacía. Para recargarlo desde cero:

```bash
make seed   # ⚠️ borra el volumen de PostgreSQL de desarrollo
```

El seed no crea usuarios. Para entrar como administrador, activa una vez
`APP_ADMIN_BOOTSTRAP_ENABLED=true` con `APP_ADMIN_EMAIL` y `APP_ADMIN_PASSWORD` en `.env`
(después vuelve a `false`); los operadores pueden registrarse desde la UI.

### 4. Arrancar el frontend

```bash
cd frontend
pnpm install
pnpm start
```

La SPA queda en <http://localhost:4200> y consume la API en `http://localhost:8080/api`.

### 5. Infraestructura AWS de desarrollo (opcional)

Solo si se va a probar el flujo de imágenes con S3, SQS y Lambda. Requiere credenciales AWS configuradas.

```bash
# Desde la raíz. Una sola vez: bucket del state remoto
cd terraform/bootstrap/state
cp terraform.tfvars.example terraform.tfvars
terraform init
terraform plan -out=state.tfplan
terraform apply state.tfplan
cd ../../..

# Entorno dev
cd terraform/environments/dev
cp terraform.tfvars.example terraform.tfvars
terraform init
terraform plan -out=dev.tfplan
terraform apply dev.tfplan
```

Completar `terraform.tfvars` (por ejemplo `internal_api_key`, `backend_api_url`) antes del `plan`. Si la Lambda debe llamar al backend local, exponerlo con `make tunnel`. Detalle completo en [`terraform/README.md`](terraform/README.md).

### Servicios locales

| Servicio | URL |
|---|---|
| Frontend | <http://localhost:4200> |
| API REST | <http://localhost:8080/api> |
| Swagger UI | <http://localhost:8080/swagger-ui.html> |
| OpenAPI JSON | <http://localhost:8080/docs> |
| Health check | <http://localhost:8081/actuator/health> |
| PostgreSQL | `localhost:5432` |

### Problemas comunes

| Síntoma | Causa probable / solución |
|---|---|
| `docker compose` pide `DB_NAME` | Falta el `.env`: ejecutar `cp .env.example .env` |
| `API_KEY es obligatoria y no puede estar vacía` | `.env` recién copiado: completar `API_KEY` y ejecutar `make env-check` |
| `bootRun` no conecta a PostgreSQL | Docker detenido o puerto `5432` ocupado |
| Los tests fallan con error de conexión | Testcontainers necesita Docker corriendo |
| `500` en endpoints con `@RequestParam`/`@PathVariable` | Compilación sin `-parameters`: usar `./gradlew bootRun`, no el compilador del IDE |
| El frontend no carga datos | Backend en `8080` y `apiUrl` correcto en `config.json` o en `environment.ts` |

---

## ⚙ Entornos de ejecución

La configuración se resuelve con **Spring Profiles**. El artefacto no activa ninguno: el perfil se indica con `SPRING_PROFILES_ACTIVE`. `./gradlew bootRun` y la configuración de VSCode activan `dev` solo para el flujo local.

| Aspecto | `dev` | `staging` | `prod` |
|---|---|---|---|
| Activación | `./gradlew bootRun` (o `SPRING_PROFILES_ACTIVE=dev`) | `SPRING_PROFILES_ACTIVE=staging` | `SPRING_PROFILES_ACTIVE=prod` |
| Datasource | `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD` | `DB_URL`, `DB_USER`, `DB_PASSWORD` | `DB_URL`, `DB_USER`, `DB_PASSWORD` |
| Esquema | Liquibase + `ddl-auto: validate` | Liquibase + `ddl-auto: validate` | Liquibase + `ddl-auto: validate` |
| SQL en consola | Sí | No | No |
| Logs | `DEBUG` | `INFO` | `WARN` / `INFO` |
| Health detallado | `show-details: always` | `show-details: never` | `show-details: never` |
| Puerto | `8080` (API) / `8081` (Actuator) | `SERVER_PORT` / `MANAGEMENT_PORT` | `SERVER_PORT` / `MANAGEMENT_PORT` |

Staging usa las mismas variables obligatorias que producción y el mismo changelog maestro (sin datos de ejemplo); solo cambia el nivel de logs.

En desarrollo, `application-dev.yml` importa el `.env` de la raíz (`spring.config.import`) y Docker Compose lo usa para interpolar `compose.dev.yml`. En producción Spring Boot no lee `.env`: usa las variables del entorno. El archivo está en `.gitignore`; la plantilla versionada es [`.env.example`](.env.example). Las variables reales del sistema operativo tienen prioridad sobre el `.env`.

En producción son obligatorias `SPRING_PROFILES_ACTIVE`, `DB_URL`, `DB_USER`, `DB_PASSWORD`, `API_KEY`, `REMEMBER_ME_KEY`, `CORS_ALLOWED_ORIGINS`, `AWS_S3_BUCKET_NAME` y `AWS_S3_PUBLIC_URL`. La aplicación falla al arrancar si falta cualquiera o si `API_KEY`/`REMEMBER_ME_KEY` conservan un placeholder `dev-only-*`. Los defaults, secretos y diferencias entre perfiles están en [`docs/configuration.md`](docs/configuration.md); el flujo de despliegue, en [`docs/deployment.md`](docs/deployment.md).

Las imágenes Docker (`Dockerfile` y `frontend/Dockerfile`) no hornean el entorno: se construyen una vez y cambian de staging a producción solo con variables. Ver [`docs/deployment.md`](docs/deployment.md#imágenes-de-contenedor).

El frontend no se recompila por entorno: lee `config.json` en runtime (`apiUrl`, `registrationEnabled`). Se genera con `API_URL=https://api.bodegatech.com/api REGISTRATION_ENABLED=false ./scripts/frontend-config.sh` (o `make config-frontend`); si falta, usa los valores del build.

```bash
# Cambiar de perfil
./gradlew bootRun --args='--spring.profiles.active=prod'

# O mediante variable de entorno
SPRING_PROFILES_ACTIVE=prod ./gradlew bootRun
```

---

## 📖 Documentación de la API

Con el backend levantado, el contrato completo está en Swagger:

| Recurso | Enlace |
|---|---|
| Swagger UI | [http://localhost:8080/swagger-ui.html](http://localhost:8080/swagger-ui.html) |
| OpenAPI JSON | [http://localhost:8080/docs](http://localhost:8080/docs) |

Swagger es la fuente de verdad: allí están los esquemas, parámetros, códigos de estado y ejemplos de cada endpoint. En este README solo se resumen las convenciones transversales.

- Los endpoints de negocio viven bajo `/api/...`. **No hay `context-path` global**: cada controlador declara el prefijo en su `@RequestMapping`. Actuator queda en la raíz (`/actuator/...`) pero en su propio puerto (`8081`), separado de la API.
- Las respuestas exitosas usan el envelope `ApiResponse<T>` con la forma `{ "success": true, "message": "...", "data": ... }`.
- Los errores usan RFC 9457 (`application/problem+json`): `type`, `title`, `status`, `detail`, `instance`, `timestamp` y, en validación, `errors` por campo. Un conflicto de negocio es **409**, no 422.
- Los listados paginados devuelven en `data`: `items`, `currentPage`, `pageSize`, `totalElements`, `totalPages` e `isLast`. La paginación es 1-based: `page=1` es la primera página.
- `page`, `size`, `sortBy`, `direction` y `days` son estrictos: un valor inválido responde **400**. `size` va de 1 a 100 y `direction` acepta `ASC`/`DESC` sin distinguir mayúsculas.
- `ProductDetail` (`GET /api/products/{id}`) incluye `version`; `ProductDto` y `ProductSummaryDto` no. Las peticiones de actualización no envían `version`: el `@Version` de JPA protege contra modificaciones concurrentes dentro de la transacción. Hoy un conflicto de locking no se traduce a 409 y termina en un **500** (`internal-error`).
- Los callbacks internos (Lambda → backend) requieren el header `X-Internal-Api-Key` con el valor de `API_KEY`.

---

## 🩺 Observabilidad — Health checks

Spring Boot Actuator expone los probes estándar en el **puerto de management** (`8081`), fuera de `/api` y sin el envelope `ApiResponse`. En `:8080` esos paths devuelven 404: el plano de gestión no se publica.

| Endpoint | Propósito | Respuesta |
|---|---|---|
| `GET /actuator/health` | Salud agregada | `200 {"status":"UP"}` / `503 {"status":"DOWN"}` |
| `GET /actuator/health/liveness` | El proceso está vivo | `200 UP` / `503 DOWN` |
| `GET /actuator/health/readiness` | Puede recibir tráfico (proceso + PostgreSQL) | `200 UP` / `503 DOWN` |
| `GET /actuator/prometheus` | Métricas en formato Prometheus (scrape) | `200` texto |

```bash
curl -i http://localhost:8081/actuator/health
curl -i http://localhost:8081/actuator/health/readiness
```

`/actuator/prometheus` (mismo puerto) expone las métricas de Micrometer: HTTP, pool de Hikari,
JVM, Tomcat y eventos de Logback. Está listo para que Prometheus lo scrapee.

Se exponen `health`, `metrics` y `prometheus`; `env`, `configprops`, `beans` y el resto quedan deshabilitados. `readiness` devuelve `503` mientras corren las migraciones de Liquibase o si PostgreSQL no responde. Los endpoints de Actuator (health y prometheus) aparecen en Swagger UI bajo la etiqueta **Observabilidad**.

---

## 🎨 Frontend — BodegaTech UI

SPA en Angular 21.2 con standalone components, signals, lazy loading y Tailwind CSS v4. Los requisitos (Node 22 y pnpm 10.30.3) y el arranque están en [Cómo iniciar](#-cómo-iniciar).

| Ruta | Vista |
|---|---|
| `/login` | Autenticación |
| `/dashboard` | Panel principal |
| `/inventory` · `/inventory/movements` | Inventario y movimientos |
| `/parametrization/{products,categories,units,suppliers,warehouses}` | Parametrización |
| `/reports` · `/admin` | Reportes y administración |

La URL del backend se configura en `frontend/src/environments/environment.ts` (`apiUrl`, por defecto `http://localhost:8080/api`). El backend permite CORS desde `http://localhost:4200` por defecto; se cambia con `CORS_ALLOWED_ORIGINS`.

`pnpm build` ejecuta `ng lint && ng build`: un error de lint rompe el build. Si cambia `frontend/package.json`, actualizar `frontend/pnpm-lock.yaml` con `pnpm install`.

---

## ☁ Almacenamiento de imágenes — AWS S3

Las imágenes de producto se guardan en **Amazon S3**. El backend genera **presigned URLs**, de modo que el navegador sube el archivo directamente a S3 sin recibir credenciales AWS.

1. El cliente pide una URL firmada al backend.
2. El backend la genera con expiración configurable.
3. El cliente hace `PUT` del archivo directo a S3.
4. Al completarse el `PUT`, S3 notifica a SQS y la Lambda **descarga el original, genera las
   versiones WebP (thumb y medium) y las sube al mismo bucket**. Después notifica al backend
   (`PATCH /api/product-images/{id}/processed`). El cliente confirma la subida en el backend
   para registrar la imagen.

La configuración vive en `application.yml` bajo `app.aws.*` y se alimenta de `.env` en desarrollo. Las variables son `AWS_REGION`, `AWS_ACCESS_KEY_ID`, `AWS_SECRET_ACCESS_KEY`, `AWS_S3_BUCKET_NAME`, `AWS_S3_PUBLIC_URL` y `AWS_S3_PRESIGNED_EXPIRATION` (15 minutos por defecto); el catálogo está en [`docs/configuration.md`](docs/configuration.md) y los valores de ejemplo en [`.env.example`](.env.example). El acceso IAM se limita a `s3:PutObject`, `s3:GetObject` y `s3:DeleteObject` sobre `/products/*`. Las credenciales **nunca** se versionan ni se hardcodean.

---

## ☁ Terraform — Infraestructura AWS

Infraestructura como código en `terraform/`, separada por entornos y con un módulo compartido:

| Entorno | Directorio | State key |
|---|---|---|
| dev | `terraform/environments/dev` | `dev/terraform.tfstate` |
| prod | `terraform/environments/prod` | `prod/terraform.tfstate` |

La lógica vive en `terraform/modules/image-processing`; el bucket de state remoto (S3 con locking nativo) se crea una sola vez con `terraform/bootstrap/state`.

**Recursos principales:** bucket S3 de imágenes, cola SQS + Dead Letter Queue, Lambda Node.js 22 (ARM64), rol y política IAM de mínimo privilegio, y logs/métricas/alarmas en CloudWatch.

Cada entorno usa su propio `terraform.tfvars` (ignorado por Git), basado en `terraform.tfvars.example`. Las variables relevantes son `backend_api_url`, `internal_api_key`, `allowed_origins`, `webp_quality`, `alarm_emails` y `log_retention_days`.

Los comandos de arranque están en [Cómo iniciar](#-cómo-iniciar); el flujo completo, variables y consideraciones de importación están en [`terraform/README.md`](terraform/README.md).

> Requiere Terraform ≥ 1.11 y credenciales AWS (`AWS_ACCESS_KEY_ID`/`AWS_SECRET_ACCESS_KEY` o un perfil). No versionar `terraform.tfvars`, state ni `*.tfplan`. No ejecutar `apply` sin revisar el `plan`.

---

## 🧪 Testing

```bash
# Atajos con Make (desde la raíz)
make test-backend          # suite completa del backend (Docker)
make test-backend-coverage # suite + reporte y umbral JaCoCo (85/75)
make test-frontend         # Vitest, sin watch
make test                  # backend + frontend

# E2E (Playwright + backend real; requiere :8080 libre)
make e2e-up                # PostgreSQL E2E en :5433
make test-e2e              # backend E2E + Playwright
make e2e-reset             # borra el volumen E2E y vuelve al seed

# Todos los tests del backend
./gradlew test

# Un módulo concreto
./gradlew test --tests "com.afperdomo.bodegatech.module.product.*"

# Tests + cobertura
./gradlew test jacocoTestReport
# → build/reports/jacoco/test/html/index.html
```

Los tests de integración usan **Testcontainers**, que levanta un PostgreSQL real en Docker. Docker debe estar corriendo o los tests fallan con error de conexión.

> JaCoCo está configurado (0.8.16) con umbral **85% líneas / 75% ramas** y excluye `*MapperImpl` (código generado). Cobertura actual del backend: **95.9% de líneas** y **85.9% de ramas** (ver [`docs/testing.md`](docs/testing.md)).

Suites actuales: **322 tests definidos, 322 ejecutados, 0 fallos** — 245 unitarios, 44 de contrato HTTP, 32 de integración y 1 smoke. Docker solo lo necesita la suite de integración, pero `./gradlew test` la incluye, así que el comando completo requiere Docker.

CI de backend: [`.github/workflows/backend-ci.yml`](.github/workflows/backend-ci.yml) ejecuta tests y cobertura en cada push/PR que toque el backend.

La suite E2E ([`frontend/e2e/`](frontend/e2e/)) usa Playwright contra el backend real con una
PostgreSQL aislada en `:5433` (`compose.e2e.yml`) y datos del seed de desarrollo. Cubre 6 flujos y
17 tests: login/logout, navegación por rol, dashboard, listados, edición de producto e inventario.
El flujo de imágenes/S3 queda fuera a propósito. CI:
[`.github/workflows/frontend-e2e.yml`](.github/workflows/frontend-e2e.yml) en nightly, manual y PRs
con la label `run-e2e`; ver [`docs/frontend-testing.md`](docs/frontend-testing.md) y
[`docs/adr/0019`](docs/adr/0019-pruebas-e2e-playwright.md).

La cobertura de ambas capas se publica en [Codecov](https://app.codecov.io/gh/afperdomo2/bodegatech) con OIDC (sin secretos). Los badges de cobertura del README reflejan la rama `main`.

> Codecov mide distinto: cuenta las líneas **parcialmente** cubiertas (ramas a medias) como no cubiertas, por eso sus cifras quedan por debajo de las de JaCoCo/Vitest. Ver [`docs/adr/0018`](docs/adr/0018-target-auto-en-codecov.md).

El inventario por suite, las convenciones, la cobertura y la deuda conocida están en [`docs/testing.md`](docs/testing.md).

---

## 📚 Documentación interna

| Documento | Contenido |
|---|---|
| [`RUNBOOK.md`](RUNBOOK.md) | Operación e incidentes: diagnóstico y recuperación |
| [`CONTRIBUTING.md`](CONTRIBUTING.md) | Ramas, commits, tests y proceso de PR |
| [`LICENSE.md`](LICENSE.md) | Licencia PolyForm Noncommercial 1.0.0 |
| [`docs/architecture.md`](docs/architecture.md) | Arquitectura, carpetas, perfiles y migraciones |
| [`docs/adr/`](docs/adr/README.md) | Decisiones de arquitectura: contexto, alternativas y consecuencias |
| [`docs/database.md`](docs/database.md) | Modelo entidad-relación, tablas, índices y reglas de datos |
| [`docs/backend.md`](docs/backend.md) | Spring Boot, JPA, servicios, controladores, índices |
| [`docs/testing.md`](docs/testing.md) | Inventario de suites, convenciones, cobertura y deuda conocida |
| [`docs/frontend.md`](docs/frontend.md) | Angular, signals, Tailwind, testing y skills |
| [`docs/api-conventions.md`](docs/api-conventions.md) | Convenciones REST (en errores y paginación manda el código actual) |
| [`docs/configuration.md`](docs/configuration.md) | Catálogo de variables, defaults, secretos y perfiles |
| [`docs/deployment.md`](docs/deployment.md) | Build, Docker, despliegue y CI |
| [`terraform/README.md`](terraform/README.md) | Infraestructura AWS en detalle |
| [`AGENTS.md`](AGENTS.md) | Reglas de trabajo para agentes y contexto del proyecto |

### Skills del agente (OpenCode)

El repositorio versiona `skills-lock.json`; las skills instaladas viven en `.agents/` (ignorado por Git). Tras clonar:

```bash
npx -y skills@latest experimental_install
npx skills ls   # verificar
```

| Área | Skills |
|---|---|
| Angular / UI | `angular-developer`, `frontend-design`, `tailwind-css-patterns`, `accessibility` |
| Backend | `java-springboot`, `java-junit`, `java-testcontainers`, `java-docs`, `postgresql-optimization` |
| Infra | `docker-compose-patterns`, `terraform-engineer` |
| Utilidades | `find-skills` |

> Al agregar o actualizar una skill, usar `npx skills add …` / `npx skills update` y versionar el `skills-lock.json` resultante.

---

## 🚀 Versiones y releases

El proyecto usa **Semantic Versioning** (`vX.Y.Z`) y releases automáticas con **semantic-release**
al mergear `develop` en `main`.

| Commits | Versión |
|---|---|
| `fix` | PATCH |
| `feat` | MINOR |
| `feat!` / `BREAKING CHANGE` | MAJOR |
| `docs`, `test`, `ci`, `chore` | Sin release |

Cada release queda en [GitHub Releases](https://github.com/afperdomo2/bodegatech/releases) y la
versión de la aplicación se toma del último tag. Detalles y hooks en
[`CONTRIBUTING.md`](CONTRIBUTING.md).

## 🤝 Contribuir

Las reglas de ramas, commits, tests y Pull Requests están en [`CONTRIBUTING.md`](CONTRIBUTING.md).
En resumen: rama corta desde `develop`, PR a `develop`, y solo `develop` promueve a `main` con el CI
en verde.

## 📄 Licencia

Distribuido bajo **PolyForm Noncommercial 1.0.0** (ver [`LICENSE.md`](LICENSE.md)): puedes clonarlo,
usarlo, modificarlo y compartirlo con fines **no comerciales**. El uso comercial requiere una
licencia aparte; contacta a [@afperdomo2](https://github.com/afperdomo2).

> Es una licencia *source-available*, no OSI open source: el código es público, pero su uso
> comercial no está permitido.

---

## 👤 Autor

**Andrés Felipe Perdomo** — [@afperdomo2](https://github.com/afperdomo2)

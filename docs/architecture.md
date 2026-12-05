# 🏗 Arquitectura — BodegaTech

Referencia técnica de la arquitectura: qué piezas existen, cómo se conectan, dónde vive cada
configuración y qué reglas no se rompen. El [README](../README.md) resume; aquí está el detalle.

---

## 📚 Contenido

1. [🧰 Stack y versiones](#-stack-y-versiones)
2. [🏗 Arquitectura general](#-arquitectura-general)
3. [🧱 Backend](#-backend)
4. [🎨 Frontend](#-frontend)
5. [🌍 Perfiles de entorno](#-perfiles-de-entorno)
6. [🚀 Secuencia de arranque](#-secuencia-de-arranque)
7. [🐘 Base de datos y migraciones](#-base-de-datos-y-migraciones-liquibase)
8. [☁ Integraciones AWS](#-integraciones-aws)
9. [🩺 Observabilidad](#-observabilidad)
10. [📡 Contratos de la API](#-contratos-de-la-api)
11. [🧠 Decisiones de arquitectura](#-decisiones-de-arquitectura)
12. [📋 Recetas: ¿dónde agrego…?](#-recetas-dónde-agrego)
13. [🚧 Trampas conocidas](#-trampas-conocidas)
14. [📚 Documentos relacionados](#-documentos-relacionados)

---

## 🧰 Stack y versiones

| Capa | Tecnología | Versión |
|------|-----------|---------|
| Lenguaje backend | Java | 25 (toolchain de Gradle) |
| Framework | Spring Boot | 4.0.5 |
| Build | Gradle (wrapper incluido) | 9.x |
| Persistencia | Spring Data JPA + Hibernate | BOM de Boot |
| Base de datos | PostgreSQL (Docker) | 16 |
| Migraciones | Liquibase (`spring-boot-starter-liquibase`) | BOM de Boot |
| Validación | Bean Validation (`spring-boot-starter-validation`) | BOM de Boot |
| Mapeo | MapStruct + Lombok | 1.6.0 |
| API Docs | SpringDoc OpenAPI | **3.0.3** (3.x obligatorio con Boot 4) |
| Tests backend | JUnit 5 + Mockito + Testcontainers | BOM de Boot |
| Frontend | Angular (standalone, signals) | 21.2 |
| Estilos | Tailwind CSS | v4 |
| Runtime frontend | Node + pnpm | 22 (`.nvmrc`) / 10.30.3 |

> **SpringDoc 2.x rompe Spring Boot 4.x** (`NoSuchMethodError`). No bajar de 3.0.3.

---

## 🏗 Arquitectura general

Vista completa: la SPA consume la API REST (y Actuator) por HTTP; el backend persiste en
PostgreSQL vía JPA/Liquibase y delega las imágenes en AWS, donde S3, SQS y Lambda procesan y
notifican el resultado.

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="images/architecture-general-dark.png">
  <img alt="Arquitectura general: SPA Angular, backend Spring Boot con API REST, Actuator, dominio y JPA/Liquibase, PostgreSQL, y S3, SQS (con DLQ), Lambda, CloudWatch y SNS en AWS" src="images/architecture-general.png">
</picture>

> Los diagramas se generan con la skill `stack-diagram` desde [`images/src/`](images/src): para
> cambiarlos, editar el HTML correspondiente y volver a renderizar.

**Cómo leerlo**

- **Dos planos de despliegue.** En local corren SPA, backend y PostgreSQL; AWS es opcional y
  solo interviene si se van a probar imágenes. Sin credenciales AWS la aplicación arranca
  igual: fallan únicamente las operaciones que tocan S3.
- **PostgreSQL es la única fuente de verdad.** S3 guarda binarios; las *claves* de esos objetos
  (`thumbnailKey`, `mediumKey`) viven en la tabla `product_images`.
- **El navegador habla directo con S3** para subir (URL firmada) y para mostrar (lectura pública
  de `products/*`). El backend nunca proxya imágenes.
- **El callback de Lambda es el único canal Lambda → backend**: `PATCH
  /api/product-images/{id}/processed`, protegido por `X-Internal-Api-Key`.
- **El bucket de state de Terraform no aparece** porque no participa del runtime (ver
  [🗃 Dos planos de infraestructura](#-dos-planos-de-infraestructura)).
- **La observabilidad local es opcional.** Prometheus, Grafana y Alertmanager viven en
  `observability/` y no forman parte del runtime de la app; su diagrama está en
  [🩺 Observabilidad](#-observabilidad).

| Servicio | URL local |
|----------|-----------|
| SPA | <http://localhost:4200> |
| API REST | <http://localhost:8080/api> |
| Actuator | <http://localhost:8081/actuator/health> |
| Swagger UI | <http://localhost:8080/swagger-ui.html> |
| OpenAPI JSON | <http://localhost:8080/docs> |
| PostgreSQL | `localhost:5432` |

> **No hay `server.servlet.context-path`.** Cada controlador declara `/api/...`; Actuator y
> SpringDoc quedan en la raíz. Actuator, además, vive en el puerto de management (`8081`):
> las peticiones a `/actuator/**` en `:8080` devuelven 404. Un controlador nuevo sin prefijo
> `/api` rompe la convención.

---

## 🧱 Backend

### 📦 Estructura de módulos

```
src/main/java/com/afperdomo/bodegatech/
├── common/
│   ├── audit/        ← BaseEntity (id UUID, createdAt, updatedAt, version)
│   ├── exception/    ← GlobalExceptionHandler + jerarquía de excepciones
│   ├── logging/      ← LevelColorConverter (color por nivel de log en dev)
│   ├── response/     ← ApiResponse<T>, PagedResponse<T>
│   └── util/         ← SkuGenerator, S3PresignedUrlGenerator
├── config/           ← JPA, OpenAPI, CORS/interceptores, AWS
└── module/
    └── {modulo}/
        ├── controller/
        ├── service/       ← interfaz *Service + *ServiceImpl
        ├── repository/
        ├── entity/        ← extiende BaseEntity
        ├── dto/
        │   ├── request/   ← Create*Request, Update*Request
        │   └── response/  ← *Dto, *SummaryDto, *Detail
        └── mapper/        ← MapStruct *Mapper
```

Un módulo nuevo copia **exactamente** esta estructura; el paquete `module` no admite clases
sueltas. Los controladores hablan solo con su `service` y nunca importan `entity` ni `repository`
(ni del propio módulo). Entre módulos, un `service` sí puede inyectar el `repository`/`entity`
de otro para validar referencias (por ejemplo `ProductService` valida categoría, proveedor y
unidad); lo que no se hace es inyectar el `service` de otro módulo.

Todo módulo nuevo incluye sus tests en el espejo de `src/test/java`: `*ServiceTest` para las
reglas de negocio, `*ApiContractTest` para los endpoints y `*RepositoryTest` si agrega queries
o `Specification`. La definición de terminado y la matriz de decisión están en
[`testing.md`](testing.md).

| Módulo | Base | Endpoints |
|--------|------|-----------|
| `product` | `/api/products` | `GET`, `GET /{id}`, `POST`, `PATCH /{id}`, `DELETE /{id}` |
| `product` (imágenes) | `/api/products/{productId}/images` | `GET`, `POST /presigned`, `POST /confirm`, `PATCH /{imageId}/set-main`, `DELETE /{imageId}` |
| `product` (callbacks) | `/api/product-images` | `PATCH /{imageId}/processed` (interno) |
| `category` | `/api/categories` | `GET`, `GET /{id}`, `POST`, `PATCH /{id}`, `DELETE /{id}` |
| `supplier` | `/api/suppliers` | `GET`, `GET /{id}`, `POST`, `PATCH /{id}`, `DELETE /{id}` |
| `warehouse` | `/api/warehouses` | `GET`, `GET /{id}`, `POST`, `PATCH /{id}`, `DELETE /{id}` |
| `unit` | `/api/units` | `GET`, `GET /{id}`, `GET /{id}/related`, `POST`, `PATCH /{id}`, `DELETE /{id}` |
| `inventory` | `/api/inventories` | `GET`, `GET /{id}` (consulta; los cambios entran por movimientos) |
| `inventorymovement` | `/api/movements` | `GET`, `GET /{id}`, `POST`, `POST /{id}/details` |
| `dashboard` | `/api/dashboard` | `GET /summary` (solo lectura, agregados de inventario y movimientos) |
| `report` | `/api/reports` | `GET /summary?days=` (solo lectura, periodo vs periodo anterior) |
| `auth` | `/api/auth` | `POST /register`, `POST /login`, `GET /me`, `PATCH /me`, `PATCH /password`, `POST /logout` |
| `user` | `/api/users` | `GET`, `GET /stats`, `GET /{id}`, `POST`, `PATCH /{id}`, `DELETE /{id}` (solo ADMIN) |

### 🔁 Flujo de una petición

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="images/request-flow-dark.png">
  <img alt="Flujo de una petición: HTTP, Controller con @Valid, Service transaccional, Repository JPA y PostgreSQL; MapStruct mapea entidad a DTO y las excepciones pasan por GlobalExceptionHandler a ProblemDetail" src="images/request-flow.png">
</picture>

| Capa | Responsabilidad | Reglas |
|------|-----------------|--------|
| `controller/` | HTTP, `@Valid`, códigos de estado | No accede a repositorios ni entidades |
| `service/` | Reglas de negocio y transacciones (`@Transactional`) | Interfaz + `Impl`; es la única capa que conoce varias entidades |
| `repository/` | Acceso a datos con Spring Data JPA | Sin lógica de negocio |
| `mapper/` | Conversión entidad ↔ DTO (MapStruct) | Generado en build; requiere `annotationProcessor` |

Los DTOs nunca exponen entidades. `ProductDetail` (`GET /api/products/{id}`) incluye `version`;
`ProductDto` y `ProductSummaryDto` no.

### 🧩 Capa transversal (`common/`)

| Pieza | Contenido | Efecto |
|-------|-----------|--------|
| `audit/BaseEntity` | `id` UUID, `createdAt`, `updatedAt`, `version` | Auditoría automática (`@EnableJpaAuditing`) y **optimistic locking** con `@Version` |
| `response/ApiResponse<T>` | `success`, `message`, `data`, `errors` | Envelope de **éxito** (`errors` es legado; no se usa) |
| `response/PagedResponse<T>` | `items`, `currentPage`, `pageSize`, `totalElements`, `totalPages`, `isLast` | Paginación propia: no expone `content/page/size` de Spring |
| `exception/` | `BusinessException`, `ResourceNotFoundException`, `CategoryInUseException`, `NitAlreadyExistsException`, `WarehouseCodeAlreadyExistsException`, `SkuGenerationException` | Se traducen a `ProblemDetail` con un `type` propio |
| `util/SkuGenerator` | Generación de SKU de producto | Lanza `SkuGenerationException` (500) si no puede garantizar unicidad |
| `util/S3PresignedUrlGenerator` | Firma de URLs de subida | Expiración configurable (`app.aws.s3.*`) |
| `logging/LevelColorConverter` | Color ANSI por nivel para el patrón de consola de `dev` | Registrado como `%levelColor` en `logback-spring.xml`; respeta `spring.output.ansi.enabled` |
| `observability/RequestIdFilter` | `requestId` por petición en el MDC y en `X-Request-Id` | Todas las líneas de una petición comparten id; es correlación, no idempotencia |
| `idempotency/IdempotencyFilter` | Reserva y repetición de respuestas de POST con `Idempotency-Key` | Reintentar no duplica el efecto; estado en `idempotency_keys` (ADR-0033) |

Mapeo excepción → respuesta (`GlobalExceptionHandler`):

| Excepción | HTTP | `type` |
|-----------|------|--------|
| `ResourceNotFoundException` | 404 | `.../errors/not-found` |
| `BusinessException` | 409 | `.../errors/conflict` |
| `CategoryInUseException` | 409 | `.../errors/category-in-use` (+ `categoryName`, `productCount`) |
| `MethodArgumentNotValidException` | 400 | `.../errors/validation-error` (+ `errors{ campo: mensaje }`) |
| `InvalidRequestException` | 400 | `.../errors/validation-error` (+ `errors{ campo: mensaje }`) |
| `MethodArgumentTypeMismatchException` | 400 | `.../errors/validation-error` (+ `errors{ parámetro: mensaje }`) |
| `HttpMessageNotReadableException` | 400 | `.../errors/validation-error` (JSON malformado o tipo inválido) |
| `PayloadTooLargeException` | 413 | `.../errors/payload-too-large` (cuerpo > 1 MB) |
| `HttpRequestMethodNotSupportedException` | 405 | `.../errors/method-not-allowed` (+ `Allow`) |
| `HttpMediaTypeNotSupportedException` | 415 | `.../errors/unsupported-media-type` |
| `SkuGenerationException` | 500 | `.../errors/sku-generation-error` |
| `EmailAlreadyExistsException` | 409 | `.../errors/email-already-exists` (+ `errors.email`) |
| `RegistrationDisabledException` | 403 | `.../errors/registration-disabled` |
| `BadCredentialsException` | 401 | `.../errors/invalid-credentials` |
| `DisabledException` | 403 | `.../errors/account-disabled` |
| `AuthenticationException` / sin sesión | 401 | `.../errors/unauthorized` |
| `AccessDeniedException` / CSRF inválido | 403 | `.../errors/forbidden` |
| `Exception` | 500 | `.../errors/internal-error` |

Las excepciones que heredan de `BusinessException` (`NitAlreadyExistsException`,
`WarehouseCodeAlreadyExistsException`) caen en el mismo handler: responden **409** con
`type = conflict`, sin `type` propio.

`handleUnexpected` **reexpone** las excepciones de SpringDoc/Swagger: si se capturan, Swagger UI
deja de funcionar.

### 🔧 Configuración (`config/`)

| Clase | Qué configura |
|-------|---------------|
| `JpaConfig` | `@EnableJpaAuditing` + escaneo de repositorios |
| `OpenApiConfig` | Metadatos de OpenAPI, esquemas de seguridad (cookie de sesión y API key interna) y probes de Actuator |
| `WebConfig` | `CorsConfigurationSource` (`app.cors.*`) y registro de `ApiKeyInterceptor` **solo** en `/api/product-images/*/processed` |
| `ApiKeyInterceptor` | Exige `X-Internal-Api-Key` == `app.api-key`; si falta o no coincide responde **403** |
| `SecurityConfig` | Cadena de seguridad, sesión, CSRF, remember-me, `@EnableMethodSecurity`, `SessionRegistry` y 401/403 |
| `AdminBootstrap` | Crea el primer `ADMIN` desde `APP_ADMIN_*` si no existe |
| `UserService` / `UserController` | Administración de usuarios, multi-rol, soft delete y revocación de sesiones |
| `AwsS3Config` / `AwsProperties` | Cliente S3 (con timeouts explícitos) y propiedades `app.aws.*` (región, credenciales, bucket, public URL, expiración) |
| `RequestBodyLimitFilter` | Rechaza cuerpos mayores de 1 MB con 413 `payload-too-large`; cubre `Content-Length` y `chunked` |
| `RateLimitProperties` / `ClientIpResolver` / `RateLimitFilter` | Límite por IP en login/registro (`app.rate-limit.*`). El filtro se registra en la cadena de seguridad y responde 429 con `Retry-After`; ver [ADR-0032](adr/0032-rate-limiting-y-proteccion-de-fuerza-bruta.md) |

### 🛡 Límites y timeouts

Una petición lenta o un cuerpo enorme no debe agotar los hilos de Tomcat ni las conexiones
del pool. Los valores son constantes de configuración, no variables de entorno:

| Límite | Valor | Dónde |
|---|---|---|
| Cuerpo JSON | 1 MB (413 antes de llegar al controlador) | `RequestBodyLimitFilter` |
| Cuerpo de formulario (`application/x-www-form-urlencoded`) | 1 MB | `server.tomcat.max-http-form-post-size` |
| Body descartado al responder antes | 1 MB | `server.tomcat.max-swallow-size` |
| Espera de la petición tras aceptar la conexión | 20 s | `server.tomcat.connection-timeout` |
| Keep-alive inactivo | 15 s | `server.tomcat.keep-alive-timeout` |
| Conexiones simultáneas / cola | 1000 / 100 | `server.tomcat.max-connections` / `accept-count` |
| Consulta JPA | 5 s | `spring.jpa.properties.jakarta.persistence.query.timeout` |
| Llamada a S3 | 10 s total, 5 s por intento | `AwsS3Config` |

El filtro corre antes de Spring Security, así que un login/registro con un cuerpo gigante se
corta igual. `PayloadTooLargeException` se traduce a **413** con `type`
`.../errors/payload-too-large`, incluso cuando Jackson la envuelve en
`HttpMessageNotReadableException`.

El **rate limiting** es la excepción a esa lista de constantes: sus umbrales
(`RATE_LIMIT_*` y `APP_AUTH_*`) sí cambian por entorno y se configuran con variables
de entorno. Aplica solo a login/registro y responde **429** con `Retry-After`; el
detalle está en [ADR-0032](adr/0032-rate-limiting-y-proteccion-de-fuerza-bruta.md).

---

## 🎨 Frontend

### 📁 Estructura de carpetas

```
frontend/src/app/
├── app.config.ts      ← provideRouter + provideHttpClient(withInterceptors)
├── app.routes.ts      ← rutas raíz con lazy loading por feature
├── core/
│   ├── auth/          ← AuthService, guards (auth/guest/role) y authInterceptor
│   ├── constants/     ← enums y labels (UNIT_TYPE_OPTIONS, etc.)
│   ├── components/    ← piezas sin estado propio (p. ej. toggle-switch)
│   ├── interceptors/  ← errorInterceptor (ProblemDetail → AppError)
│   ├── models/        ← interfaces TS (requests/, responses/, api.models.ts, auth.models.ts)
│   └── services/      ← un servicio HTTP por recurso + ApiService base + UserService
├── shared/
│   ├── components/    ← bt-* reutilizables (modal, data-table, toast, badge,
│   │                     page-header, rich-select, search-input, stat-card,
│   │                     toggle, image-thumbnail, movement-type-badge)
│   └── services/      ← ModalService, ToastService
├── layout/
│   ├── main-layout/   ← armazón; <bt-modal> y <bt-toast> van AQUÍ
│   ├── sidebar/
│   └── topbar/
└── features/          ← lazy loading
    ├── auth/          ← /login y /register con guards y formularios reales
    ├── dashboard/
    ├── inventory/     ← inventory/ + movements/ + movements-register/
    ├── parametrization/ ← products, categories, units, suppliers, warehouses
    ├── reports/
    ├── profile/       ← /profile: datos propios y cambio de contraseña
    └── admin/         ← users/: gestión de usuarios (solo ADMIN)
```

### 🔄 Flujo de datos en features CRUD

```
Page (smart)
  ├─ Inyecta StateService + ModalService + ToastService
  ├─ @ViewChild a cada modal component (para obtener templateRef)
  ├─ openXModal() → state.loadById()
  │   + modalService.open({ template: modalComponent.templateRef })
  ├─ confirmX() → form.markAllTouched() → state.createX() / updateX()
  └─ effect(operationSuccess) → modalService.close() + toastService.success()
```

- **Estado con signals** en `features/{feature}/state/*-state.service.ts`: la página no guarda
  listas ni flags, los lee del state service.
- **El modal de edición siempre recarga** (`GET /{id}`) al abrir; nunca reutiliza la fila del
  listado.
- **Errores normalizados una sola vez**: `errorInterceptor` convierte `ProblemDetail` en
  `AppError` (`status`, `message`, `fieldErrors`, `categoryName`, `productCount`).

### 🧭 Rutas, layout y manejo de errores

- `app.routes.ts` monta cada feature con `loadChildren` y `MainLayoutComponent` como padre;
  `/login` y `/register` quedan **fuera** del layout y usan `guestGuard`.
- El layout raíz usa `authGuard`; una ruta protegida sin sesión redirige a
  `/login?returnUrl=...`.
- `/profile` está disponible para cualquier usuario autenticado; el menú de cuenta del topbar
  (`bt-user-menu`) lleva a él y a cerrar sesión.
- `/admin` añade `roleGuard` con `data.roles: ['ADMIN']`; el sidebar oculta la entrada a
  usuarios sin ese rol. `/reports` exige `ADMIN`, `SUPERVISOR` o `CONSULTOR`, y
  `/inventory/movements-register` exige `ADMIN`, `SUPERVISOR` u `OPERADOR`.
- Los permisos por acción (`products:write`, `movements:adjust`, `users:manage`, etc.) viven
  en `core/auth/permissions.ts`; las páginas ocultan botones y columnas con `AuthService.can`.
  El backend vuelve a validar con `@PreAuthorize`.
- Comodín `**` y raíz redirigen a `/dashboard`.
- `<bt-modal>` y `<bt-toast>` viven en `main-layout`, no en cada página: así sobreviven a la
  navegación.
- `errorInterceptor` normaliza `ProblemDetail` y `authInterceptor` añade credenciales, CSRF y
  gestiona el `401` global. Las llamadas al backend usan `withCredentials`; el `PUT` directo a
  S3 no.

---

## 🌍 Perfiles de entorno

| Aspecto | `dev` | `staging` | `prod` |
|---------|---------------------|---------------------|--------|
| Activación | `./gradlew bootRun` (la tarea añade `dev`) o `SPRING_PROFILES_ACTIVE=dev` | `SPRING_PROFILES_ACTIVE=staging` | `SPRING_PROFILES_ACTIVE=prod` |
| Datasource | `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD` | `DB_URL`, `DB_USER`, `DB_PASSWORD` | `DB_URL`, `DB_USER`, `DB_PASSWORD` |
| Esquema | Liquibase + `ddl-auto: validate` | Liquibase + `ddl-auto: validate` | Liquibase + `ddl-auto: validate` |
| Changelog | `db.changelog-dev.yaml` (maestro + seed) | `db.changelog-master.yaml` | `db.changelog-master.yaml` |
| SQL en consola | `show-sql: true` + TRACE de bindings | No | No |
| Logs | `DEBUG` para el proyecto | `INFO` raíz y proyecto | `WARN` raíz, `INFO` proyecto |
| Health | `show-details: always` | `show-details: never` (heredado) | `show-details: never` (heredado) |
| Sesión HTTP | Persistida en `.sessions/`: sobrevive a un reinicio ordenado ([ADR-0028](adr/0028-persistencia-de-sesiones-de-tomcat-en-desarrollo.md)) | En memoria; continuidad vía remember-me | En memoria; continuidad vía remember-me |
| Puerto | `8080` | `SERVER_PORT` (default `8080`) | `SERVER_PORT` (default `8080`) |
| `.env` | Solo `application-dev.yml`: `spring.config.import: optional:file:./.env[.properties]` | No: variables del despliegue | No: variables del despliegue |

Las variables del sistema operativo ganan sobre el `.env`. En `staging` y `prod` son obligatorias
`DB_URL`, `DB_USER`, `DB_PASSWORD`, `API_KEY` (no vacía) y `REMEMBER_ME_KEY` (sin valor por
defecto: la app no arranca si falta). El artefacto no activa ningún perfil: si
`SPRING_PROFILES_ACTIVE` no está definido, arranca sin perfil y falla al configurar el datasource.
El catálogo completo está en [`configuration.md`](configuration.md).

`DeploymentConfigValidator` se activa en ambos perfiles desplegados y aborta el arranque si faltan
`DB_URL`, `DB_USER`, `DB_PASSWORD`, `API_KEY`, `REMEMBER_ME_KEY`, `CORS_ALLOWED_ORIGINS`,
`AWS_S3_BUCKET_NAME` o `AWS_S3_PUBLIC_URL`. También rechaza los placeholders `dev-only-*`.

Las imágenes de contenedor (ADR-0023) tampoco hornean el perfil: el mismo artefacto sirve para
`staging` y `prod` cambiando solo las variables. Ver
[`deployment.md` → Imágenes de contenedor](deployment.md#imágenes-de-contenedor).

---

## 🚀 Secuencia de arranque

1. `BodegatechApplication` levanta el contexto Spring Boot.
2. Se activa el perfil indicado en `SPRING_PROFILES_ACTIVE` (`dev` lo añade `./gradlew bootRun`; sin perfil no se carga ninguna configuración de datasource y el arranque falla).
3. Liquibase aplica las migraciones pendientes de `db/changelog/`.
4. Hibernate **valida** el esquema (`ddl-auto: validate`) y falla si entidad y BD divergen.
5. El component scan registra controllers, services, repositories y mappers.
6. Tomcat escucha en `:8080`; Swagger UI en `/swagger-ui.html` y el JSON OpenAPI en `/docs`.
   Actuator (health) escucha en el puerto de management `:8081`.

Mientras corre el paso 3–4, `/actuator/health/readiness` responde **503** en `:8081`: esa es la
señal correcta para un balanceador, no un fallo.

### Apagado ordenado

Al recibir `SIGTERM` el orden es el inverso:

1. `readiness` pasa a `REFUSING_TRAFFIC` y el balanceador deja de enviar tráfico.
2. Tomcat cierra el puerto y espera a las peticiones en vuelo hasta 30 s
   (`spring.lifecycle.timeout-per-shutdown-phase`).
3. Se cierran JPA y Hikari y el proceso termina.

Pasado el margen, termina igual. Un `kill -TERM` devuelve **143** (128 + señal 15), que es lo
esperado. En `prod`/`staging` las sesiones en memoria no sobreviven al reinicio: la continuidad
la da el remember-me. En `dev` Tomcat las serializa en `.sessions/` y se recuperan al arrancar
([ADR-0028](adr/0028-persistencia-de-sesiones-de-tomcat-en-desarrollo.md)); un `kill -9` sí las
pierde porque no hay apagado ordenado.

---

## 🐘 Base de datos y migraciones (Liquibase)

Scripts SQL versionados en `src/main/resources/db/changelog/`, incluidos en orden por
`db.changelog-master.yaml`. Flyway **no** tiene auto-configuración en Spring Boot 4: por eso el
proyecto usa Liquibase, que corre antes de Hibernate.

> **Datos semilla (solo dev):** `application-dev.yml` apunta a `db.changelog-dev.yaml`, que
> incluye el maestro y `seed/V20261201003__seed_dev_data.sql`. `test` y `prod` usan el maestro,
> así que el seed no existe en su camino de migración. El seed se aplica solo si el catálogo está
> vacío y se recarga con `make seed` (borra el volumen). Ver [ADR-0015](adr/0015-datos-semilla-solo-en-desarrollo.md).

El modelo de datos (ER, tablas, constraints, índices y reglas) está en
[`database.md`](database.md).

### 📏 Convenciones

- **Naming:** `V{YYYYMMDD}{NNN}__{descripcion}.sql` — ejemplo:
  `V20260510001__create_measurement_units.sql`.
- **Regla absoluta:** un SQL ya aplicado no se modifica; el cambio va en una migración nueva.
- **Orden:** se aplica el orden de los `include` del master YAML; mantenerlo cronológico.
- **Una migración = un cambio coherente.** No mezclar DDL de tablas distintas sin relación.
- **Tests de integración:** Liquibase corre antes que Hibernate también en Testcontainers.

### ➕ Agregar una migración

1. Crear el `.sql` en `db/changelog/` con el naming acordado.
2. Agregar su `include` al final de `db.changelog-master.yaml`.
3. `./gradlew bootRun` → Liquibase la aplica; Hibernate valida el nuevo esquema.
4. En producción se aplica sola en el siguiente deploy.
5. Si la migración toca una entidad, actualizarla en el mismo commit o `validate` fallará.

---

## ☁ Integraciones AWS

Toda la infraestructura vive en `terraform/` (ver [terraform/README.md](../terraform/README.md)).
El backend solo conoce `app.aws.*`; no crea recursos.

### 🖼 Flujo de imágenes

El bucket es el punto de encuentro de tres actores (navegador, backend y Lambda): las imágenes
entran por un `PUT` firmado, se transforman en la Lambda y se leen de vuelta por URL pública.

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="images/image-flow-dark.png">
  <img alt="Flujo de imágenes: la SPA sube el original a S3 con URL firmada, S3 notifica a SQS, Lambda lee el original y escribe thumb/medium WebP, el backend recibe el callback PATCH y los mensajes que fallan 3 veces pasan a la DLQ" src="images/image-flow.png">
</picture>

| Paso | Quién | Acción |
|------|-------|--------|
| 1 | SPA | Pide `POST /api/products/{id}/images/presigned` y hace `PUT` directo a S3 |
| 2 | S3 | `ObjectCreated:*` con prefijo `products/` y sufijo `-original.png`/`.jpg`/`.jpeg` → SQS |
| 3 | Lambda | `GetObject` del original |
| 4 | Lambda | `PutObject` de `img-{id}-thumb.webp` (200 px) y `img-{id}-medium.webp` (800 px) |
| 5 | Lambda | `PATCH /api/product-images/{id}/processed` con `X-Internal-Api-Key` |
| 6 | SPA | Renderiza `thumbnailUrl`/`mediumUrl`, que apuntan al bucket público (`app.aws.s3.public-url`) |
| 7 | SQS | Tras **3 recepciones fallidas**, mueve el mensaje a la DLQ (`image_processing_dlq`) |

Detalles que el diagrama no muestra:

- **El filtro del evento evita el bucle.** La notificación S3 → SQS solo cubre los sufijos
  `-original.*`, así que los `.webp` que escribe la Lambda no se reprocesan.
- **La DLQ no es un reintento automático.** Un mensaje en la DLQ ya agotó sus 3 intentos: hay que
  corregir la causa y reencolarlo (`aws sqs start-message-move-task --source-arn <arn-dlq>`). La
  alarma de CloudWatch avisa por SNS cuando hay al menos uno.
- **La lectura es pública, la escritura no.** La bucket policy solo permite `s3:GetObject`
  sobre `/products/*`; el `PUT` del navegador requiere una URL firmada.
- **Ciclo de vida del registro:** nace en `PROCESSING` al confirmar la subida y pasa a `READY`
  cuando llega el callback. Solo las imágenes `READY` se ofrecen como thumbnail/medium del
  producto, así que una imagen recién subida puede tardar unos segundos en aparecer.
- **La expiración de las URLs es de 15 minutos** (`AWS_S3_PRESIGNED_EXPIRATION`): una subida
  que tarde más debe pedir una URL nueva.

### 🔐 Seguridad, credenciales y CORS

| Tema | Implementación |
|------|----------------|
| Autenticación de usuarios | Sesión `HttpOnly` (`BODEGATECH_SESSION`) + remember-me persistente. Sin JWT. Ver [ADR-0010](adr/0010-autenticacion-con-sesion-http-only.md) |
| Autorización | Cuatro roles (`ADMIN`, `SUPERVISOR`, `OPERADOR`, `CONSULTOR`) en `user_roles`; cada endpoint declara `@PreAuthorize("hasAnyRole(...)")` y `@ApiAccess` documenta los roles en OpenAPI. Ver [ADR-0020](adr/0020-modelo-de-cuatro-roles-y-autorizacion-por-endpoint.md) |
| CSRF | `csrf.spa()` de Spring Security; Angular envía `X-XSRF-TOKEN` en peticiones mutantes |
| Callbacks internos | `X-Internal-Api-Key` validado por `ApiKeyInterceptor` (403 si falta). La ruta queda `permitAll` en Spring Security para que el interceptor responda |
| Credenciales AWS | `AWS_ACCESS_KEY_ID` / `AWS_SECRET_ACCESS_KEY` por entorno; nunca en el repo |
| IAM | `s3:PutObject`, `s3:GetObject`, `s3:DeleteObject` sobre `/products/*`; la Lambda además `GetObject`/`PutObject` sobre el mismo prefijo |
| CORS | `app.cors.*` (`CORS_ALLOWED_ORIGINS`, métodos, headers, credenciales, `max-age`) |
| Rate limiting | `RateLimitFilter` limita por IP login/registro (429 + `Retry-After`); `LoginThrottleService` limita los fallos por cuenta. Ambos en memoria, por instancia. Ver [ADR-0032](adr/0032-rate-limiting-y-proteccion-de-fuerza-bruta.md) |
| Idempotencia | `IdempotencyFilter` exige `Idempotency-Key` en `POST /api/movements` y repite la respuesta guardada en `idempotency_keys`; reintentar no duplica el efecto. Ver [ADR-0033](adr/0033-idempotencia-en-post-con-tabla-de-claves.md) |
| Validación de entrada | Bean Validation con longitudes alineadas a la columna, topes de listas y precisión decimal; `q` ≤ 200 caracteres y campos JSON desconocidos rechazados (400 con `errors.<campo>`). Ver [ADR-0034](adr/0034-validacion-estricta-de-entrada-y-denegacion-por-defecto.md) |
| Rutas por defecto | `anyRequest().denyAll()`; solo se sirve la lista blanca explícita (login/registro, callback, Actuator de management, Swagger y el demo de `dev`). Ver [ADR-0034](adr/0034-validacion-estricta-de-entrada-y-denegacion-por-defecto.md) |
| Errores | `ProblemDetail` sin stacktrace ni detalles internos; 500 con mensaje genérico |

La API key es un secreto compartido: sirve para callbacks máquina→máquina, **no** sustituye a
un esquema de identidad de usuario.

### 🗃 Dos planos de infraestructura

El bucket de imágenes no debe confundirse con el bucket de state de Terraform: viven en planos
distintos.

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="images/infrastructure-planes-dark.png">
  <img alt="Dos planos: el de ejecución con SPA, backend, PostgreSQL, S3, SQS y Lambda; y el de bootstrap con terraform/environments usando el bucket S3 de state como backend" src="images/infrastructure-planes.png">
</picture>

El bucket se crea una sola vez con `terraform/bootstrap/state`; los entornos de
`terraform/environments/{dev,prod}` lo usan como backend (`dev/…`, `prod/…`). Es infraestructura
de la infraestructura: no participa en ninguna petición de la aplicación y se consulta solo
durante `terraform init/plan/apply`.

---

## 🩺 Observabilidad

| Endpoint | Propósito | Respuesta |
|----------|-----------|-----------|
| `GET /actuator/health` | Salud agregada | `200 {"status":"UP"}` / `503 DOWN` |
| `GET /actuator/health/liveness` | El proceso está vivo | `200 UP` / `503 DOWN` |
| `GET /actuator/health/readiness` | Puede recibir tráfico (proceso + PostgreSQL) | `200 UP` / `503 DOWN` |

- Se exponen `health`, `metrics` y `prometheus`; `env`, `beans`, `configprops` y el resto están
  deshabilitados.
- Actuator vive en el **puerto de management** (`8081`, `management.server.port`), separado del
  `8080` de la API. En `:8080` esos paths devuelven 404. En local escucha en `127.0.0.1`; en
  contenedor, en `0.0.0.0` sin publicar el puerto (ver [ADR-0024](adr/0024-actuator-en-un-puerto-de-management-separado.md)).
- El grupo `readiness` incluye `readinessState` y `db`: si PostgreSQL no responde, 503.
- En `dev` los detalles son visibles; en `prod` se ocultan.
- Los endpoints de Actuator (health y prometheus) aparecen en Swagger UI bajo la etiqueta
  **Observabilidad**, declarados en `OpenApiConfig` (no se activa `springdoc.show-actuator`).
- Actuator **no** usa el envelope `ApiResponse`.

### 🔗 Correlación de peticiones

`RequestIdFilter` (`common/observability/`) asigna un `requestId` a cada petición:

- reutiliza `X-Request-Id` si cumple `[A-Za-z0-9._-]{1,64}`; en caso contrario genera un UUID;
- lo publica en el MDC, así que todas las líneas de esa petición lo muestran como `[req=...]`;
- lo devuelve en la cabecera `X-Request-Id`, útil para que soporte busque el caso exacto.

Es solo correlación: no autentica ni aporta idempotencia. En `dev` lo pinta el patrón de
`logback-spring.xml`; en el resto de perfiles viaja por `logging.pattern.correlation`.

### 📊 Métricas

`micrometer-registry-prometheus` expone `GET /actuator/prometheus` en el puerto de management
(`:8081`) en formato de texto para *scrape* (pull). En `:8080` da 404.

Sin escribir código, Micrometer publica:

| Familia | Métricas | Para qué |
|---|---|---|
| HTTP | `http_server_requests_seconds_*` | volumen, códigos de estado y latencia |
| Hikari | `hikaricp_connections_*` | saturación del pool de PostgreSQL |
| JVM | `jvm_memory_*`, `jvm_gc_pause_seconds_*` | heap y pausas de GC |
| Tomcat | `tomcat_threads_*` | hilos y sesiones |
| Logback | `logback_events_total` | ERROR/WARN emitidos |

- Tag común `application="bodegatech"` (`management.metrics.tags`).
- La latencia usa buckets SLO (`50ms…5s`, `management.metrics.distribution.slo`) para que
  `histogram_quantile` calcule un p95 útil sin multiplicar series.
- La etiqueta `uri` es la plantilla de ruta (`/api/products/{id}`), nunca la URL con UUID. Las
  peticiones que no llegan a MVC (por ejemplo 401 de Security) se agrupan como `UNKNOWN`.

### 📈 Métricas de negocio

`common/observability/BusinessMetrics` añade tres señales de dominio:

| Métrica | Tipo | Etiquetas | Origen |
|---|---|---|---|
| `bodegatech_inventory_movements_total` | contador | `type` (6 valores del enum) | `createMovement` |
| `bodegatech_inventory_low_stock` | gauge | — | `count(hasLowStock())` |
| `bodegatech_product_images_processing` | gauge | — | `countByStatus(PROCESSING)` |

- Los gauges se refrescan cada 60 s con `@Scheduled`; si la BD falla, conservan el último valor y
  el scrape sigue respondiendo.
- La alerta `ImagesProcessingStuck` usa el gauge de imágenes para detectar callbacks perdidos.
- Nunca se etiqueta con `productId`, `warehouseId` ni `imageId`: la cardinalidad se dispararía.

### 🚨 Alertas

Prometheus evalúa las reglas de `observability/prometheus/alerts.yml` y las envía a
Alertmanager:

| Alerta | Condición | `for` |
|---|---|---|
| `BackendDown` | `up{job="bodegatech"} == 0` | 1m |
| `HighErrorRate` | 5xx > 5 % con tráfico mínimo | 5m |
| `HighLatency` | p95 > 500 ms | 10m |
| `DbPoolExhausted` | `hikaricp_connections_pending > 0` | 2m |
| `JvmHeapHigh` | heap > 90 % del máximo | 10m |
| `TomcatThreadsHigh` | hilos de Tomcat > 90 % | 5m |
| `ImagesProcessingStuck` | imágenes en `PROCESSING` > 0 | 10m |

- Las reglas se prueban con `make obs-test-rules` (`promtool`, series inventadas).
- Los hilos de Tomcat exigen `server.tomcat.mbeanregistry.enabled: true`; sin los MBeans,
  Micrometer solo publica sesiones.
- En local Alertmanager entrega cada alerta a **dos receptores**: email en Mailpit (`:8025`) y
  webhook en el `alert-sink`. En producción se cambia el `smarthost` por el SMTP real o se añade
  Slack.
- `BackendDown` **inhibe** `HighLatency`, `HighErrorRate`, `TomcatThreadsHigh` e
  `ImagesProcessingStuck` (mismo `job`): son síntomas del mismo problema y no deben generar ruido.
- **Sonda externa pendiente:** si se cae la máquina entera, Prometheus no evalúa `up == 0`.
  La decisión y el criterio para el despliegue están en [ADR-0029](adr/0029-alertas-de-sintomas-y-sonda-externa-diferida.md).

### 📝 Logs

- En `staging` y `prod` el log sale en **JSON** (formato `logstash`) por stdout; el runtime del
  contenedor lo captura y no se escribe ningún archivo.
- En `dev` la consola conserva el patrón con color y, además, logback escribe
  `logs/bodegatech.json` (rotación de 10 MB, 7 días, ~100 MB de tope). Alloy lo lee y lo envía a
  Loki.
- El encoder estructurado se declara en `logback-spring.xml` porque la configuración es propia:
  `logging.structured.format.console` por sí solo no aplica.
- Cada línea incluye el `requestId` del MDC, así que se puede reconstruir una petición completa.
- No se registran cuerpos de petición, cabeceras sensibles ni emails.

### 🧪 Stack local

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="images/observability-dark.png">
  <img alt="Observabilidad local: Spring Boot expone métricas en :8081, Prometheus las scrapea cada 15 s, Grafana consulta por PromQL y Loki, Alertmanager entrega las alertas por email a Mailpit y por webhook al sink, y Alloy envía los logs JSON a Loki" src="images/observability.png">
</picture>

`observability/` contiene un proyecto de Compose independiente con Prometheus, Alertmanager,
Loki, Alloy y Grafana. Scrapea `:8081` (el backend debe arrancar con
`MANAGEMENT_ADDRESS=0.0.0.0`), envía `logs/bodegatech.json` a Loki, provisiona un dashboard de
siete paneles y dispara `BackendDown` (`up == 0`). Es solo de desarrollo: no se despliega con la
app. En `dev` existe `GET /demo/error` para generar un 500 y probar la tasa de 5xx. Ver
[`observability/README.md`](../observability/README.md).

### 📈 CloudWatch y alertas

La Lambda y las colas se observan en CloudWatch, no en Actuator:

| Señal | Dónde | Qué detecta |
|---|---|---|
| Logs | `/aws/lambda/{project}-{env}-product-image-processor` (14 días dev, 30 prod) | Traza por `RequestId` e `imageId` |
| `ImageProcessingSuccess` / `ImageProcessingError` | `BodegaTech/ImageProcessing` (metric filters) | Líneas `IMAGE_PROCESSED` / `ERROR` |
| `Errors`, `Duration`, `Throttles` | `AWS/Lambda` | Fallos reales, incluidos timeouts |
| `Duration` (p95) | `AWS/Lambda` | Se acerca al timeout de 60 s |
| `ApproximateNumberOfMessagesVisible` (cola) | `AWS/SQS` | Backlog: trigger caído o throttling |
| `ApproximateNumberOfMessagesVisible` | `AWS/SQS` (DLQ) | Mensajes que no se procesaron tras 3 intentos |

- Umbrales: DLQ `>= 1` (estadística `Maximum`), errores `>= 1` en 5 min (`Sum`), duración
  `p95 > 45 s` (2 periodos) y backlog de la cola principal `>= 1` durante 3 periodos (15 min).
  Un solo fallo ya importa porque `batch_size = 1`.
- Notificación por SNS a los emails de `alarm_emails` (`terraform.tfvars`). **Con la lista
  vacía las alarmas existen pero no avisan a nadie**, que es el estado por defecto de dev.
- Un timeout de la Lambda **no** deja línea `ERROR` (el runtime mata el proceso): se detecta por
  la métrica `Errors` y por el mensaje que acaba en la DLQ, no por el metric filter.

---

## 📡 Contratos de la API

**Éxito** — envelope `ApiResponse<T>`:

```json
{ "success": true, "message": "Producto creado exitosamente", "data": { } }
```

`message` es opcional (se omite si es `null`). `errors` pertenece a métodos factory de error
que **no se usan** desde los controladores: los errores van por `ProblemDetail`.

**Listados paginados** — query params `page` (1 = primera página), `size` (10, máximo 100),
`sortBy` (`createdAt`, limitado a la whitelist del recurso) y `direction` (`DESC`, acepta
`ASC`/`DESC` sin distinguir mayúsculas), más filtros propios del recurso (por ejemplo
`isActive` en productos). Un valor inválido en cualquiera de ellos es **400**.
En `data` viaja un `PagedResponse`:

```json
{
  "items": [],
  "currentPage": 1,
  "pageSize": 10,
  "totalElements": 0,
  "totalPages": 0,
  "isLast": true
}
```

**Errores** — `application/problem+json` (RFC 9457), sin envelope:

```json
{
  "type": "https://bodegatech.com/errors/validation-error",
  "title": "Errores de validación",
  "status": 400,
  "detail": "Se encontraron 2 errores de validación en la solicitud",
  "instance": "/api/products",
  "timestamp": "2026-05-10T12:00:00.123",
  "errors": { "name": "no debe estar vacío" }
}
```

| Operación | Código |
|-----------|--------|
| Crear | `201` + envelope |
| Leer / actualizar | `200` + envelope |
| Eliminar, `set-main`, callback de Lambda | `204` sin cuerpo |
| Validación de campos, parámetros o cruce de campos | `400` + `ProblemDetail` |
| Sin sesión | `401` + `ProblemDetail` |
| Sin permisos o API key inválida | `403` + `ProblemDetail` |
| Recurso inexistente | `404` + `ProblemDetail` |
| Método HTTP no permitido | `405` + `ProblemDetail` |
| Conflicto de negocio | `409` + `ProblemDetail` |
| `Content-Type` no soportado | `415` + `ProblemDetail` |
| Error inesperado | `500` + `ProblemDetail` |

> Un conflicto de **optimistic locking** (`@Version`) todavía no se traduce a 409: termina en
> **500** `internal-error`.

---

## 🧠 Decisiones de arquitectura

Cada decisión, con su contexto, alternativas y consecuencias, vive como **ADR** en
[`adr/`](adr/README.md). Esta tabla es solo un resumen: **si hay discrepancia, manda el ADR**.

| Decisión | Consecuencia clave | ADR |
|----------|--------------------|-----|
| Errores con RFC 9457 y no con el envelope | 2xx usa envelope; errores en `application/problem+json` | [0001](adr/0001-errores-rfc-9457.md) |
| `@Version` en `BaseEntity` | Detecta ediciones concurrentes; el conflicto aún termina en 500 | [0001](adr/0001-errores-rfc-9457.md) |
| Liquibase en lugar de Flyway | El esquema se versiona y Liquibase corre antes de Hibernate | [0002](adr/0002-liquibase-en-vez-de-flyway.md) |
| `ddl-auto: validate` en todos los perfiles | Cualquier cambio de entidad exige migración, o la app no arranca | [0002](adr/0002-liquibase-en-vez-de-flyway.md) |
| Presigned URLs para subir y lectura pública de `products/*` | El navegador nunca recibe credenciales; el bucket solo es público en lectura | [0003](adr/0003-presigned-urls-para-subida-de-imagenes.md) |
| Callback de Lambda con API key compartida | Simple para máquina→máquina; sin identidad por cliente ni rotación | [0003](adr/0003-presigned-urls-para-subida-de-imagenes.md) |
| `PagedResponse` propio | Contrato mínimo y estable, distinto de `content/page/size/last` | [0004](adr/0004-paged-response-propio.md) |
| Sin `context-path` | Actuator y Swagger en la raíz; cada controlador declara `/api/...` | [0005](adr/0005-prefijo-api-explicito-sin-context-path.md) |
| Testcontainers | Docker es requisito para `./gradlew test` | [0006](adr/0006-testcontainers-para-tests-de-integracion.md) |
| Autenticación con sesión `HttpOnly` + remember-me | Revocación inmediata; sin JWT; mobile futuro con token opaco | [0010](adr/0010-autenticacion-con-sesion-http-only.md) |
| Multi-rol + soft delete de usuarios | Tabla `user_roles`, `deleted_at` separado de `is_active`, revocación de sesiones | [0011](adr/0011-gestion-de-usuarios-multi-rol-y-soft-delete.md) |
| Cuatro roles y autorización por endpoint | `@PreAuthorize` + `@ApiAccess`; roles documentados en Swagger | [0020](adr/0020-modelo-de-cuatro-roles-y-autorizacion-por-endpoint.md) |
| Perfil y contraseña autoservicio | `PATCH /api/auth/me` y `/password`; sin reset administrativo | [0012](adr/0012-autoservicio-de-perfil-y-contrasena.md) |
| Endpoint agregado del dashboard | Un `GET /api/dashboard/summary`; módulo de solo lectura sin entidad ni CRUD | [0013](adr/0013-endpoint-agregado-de-dashboard.md) |
| Endpoint agregado de reportes | `GET /api/reports/summary`; rotación aproximada porque no hay histórico de stock | [0014](adr/0014-endpoint-agregado-de-reportes.md) |
| Perfil explícito y secretos no vacíos | El artefacto no fija perfil; `API_KEY` vacía impide arrancar; AWS usa rol IAM si no hay claves | [0015](adr/0015-endurecimiento-de-la-configuracion-de-arranque.md) |
| Config runtime del frontend y prod estricto | La SPA lee `config.json`; `prod` exige CORS y bucket S3 al arrancar | [0016](adr/0016-configuracion-runtime-del-frontend-y-validacion-estricta-en-prod.md) |
| Alarmas con SNS y umbral de un evento | La DLQ y los errores avisan con un solo evento; el email vive fuera del repo | [0022](adr/0022-alertas-de-cloudwatch-con-sns-y-umbrales-por-evento.md) |
| Actuator en puerto de management separado | `8081` interno; en `:8080` los paths dan 404 y las métricas no quedan públicas | [0024](adr/0024-actuator-en-un-puerto-de-management-separado.md) |
| Métricas con Micrometer y Prometheus | Pull en `:8081`, tag `application` y buckets SLO para p95 | [0025](adr/0025-metricas-base-con-micrometer-y-prometheus.md) |
| Stack local de observabilidad separado | Prometheus + Alertmanager + Grafana en un Compose propio; no toca el de la app | [0026](adr/0026-stack-local-de-observabilidad-con-prometheus-alertmanager-y-grafana.md) |
| Logs JSON y envío local con Alloy y Loki | Dev escribe archivo JSON; staging/prod van a stdout; Loki retiene 7 días | [0027](adr/0027-logs-estructurados-y-envio-local-con-alloy-y-loki.md) |
| Alertas de síntomas y sonda externa diferida | Reglas probadas con promtool; la disponibilidad externa se decide al desplegar | [0029](adr/0029-alertas-de-sintomas-y-sonda-externa-diferida.md) |
| Mailpit e inhibiciones | Entrega local por email + webhook; `BackendDown` silencia los síntomas | [0030](adr/0030-receptor-de-alertas-local-con-mailpit-e-inhibiciones.md) |
| Imágenes Docker multi-stage y perfil `staging` | Misma imagen por entorno; no root, healthchecks y `staging` estricto como prod | [0023](adr/0023-imagenes-docker-y-perfil-staging.md) |

---

## 📋 Recetas: ¿dónde agrego…?

| Quiero… | Tocar |
|---------|-------|
| Un módulo CRUD nuevo | `module/{nuevo}/` con las 6 capas + `include` de migración + prefijo `/api/...` + tests de service, contrato y persistencia (ver [`testing.md`](testing.md)) |
| Un campo en una entidad | Migración nueva (nunca editar la aplicada) → entidad → DTO de request/response → mapper |
| Un endpoint de solo lectura | Controller del módulo existente, `@GetMapping`, delegando en el service |
| Un error de negocio nuevo | Excepción en `common/exception/` que extienda `BusinessException` (ya responde 409); si necesita `type` propio, añadir su `@ExceptionHandler` |
| Una página nueva en la SPA | `features/{feature}/pages/{page}` + ruta lazy + `StateService` si hay datos |
| Un componente reutilizable | `shared/components/bt-*` y consumirlo desde `features/` |
| Variables de entorno nuevas | `application.yml` + [`configuration.md`](configuration.md) + `.env.example` solo si se toca en local + validación si es obligatoria |
| Un recurso AWS | `terraform/modules/image-processing` si es del dominio de imágenes; si no, módulo nuevo |

Comandos seguros (siempre desde `frontend/` para la SPA):

```bash
pnpm ng generate component features/{feature}/pages/{page} --standalone --skip-tests
pnpm ng generate service core/services/{service}
```

---

## 🚧 Trampas conocidas

1. **SpringDoc 2.x con Boot 4** → `NoSuchMethodError`. Usar 3.0.3.
2. **Flyway no se auto-configura en Boot 4** → el proyecto usa Liquibase.
3. **Falta `-parameters` en el bytecode** → 500 en endpoints con `@RequestParam`/`@PathVariable`.
   Gradle lo añade; el compilador del IDE no. En desarrollo: `./gradlew bootRun`.
4. **`GlobalExceptionHandler` y SpringDoc** → no capturar excepciones de Swagger en
   `handleUnexpected` o Swagger UI deja de responder.
5. **Paginación y errores estrictos** → `page`, `size`, `sortBy`, `direction` y `days`
   inválidos responden **400**; no se corrigen en silencio.
6. **`ApiResponse` no es para errores**: los errores son `ProblemDetail`.
7. **Conflicto de `@Version`** → hoy 500, no 409.
8. **Tailwind v4**: tamaños con valores arbitrarios (`max-w-[28rem]`), no `max-w-md`.
9. **Lockfile**: cambiar `frontend/package.json` sin actualizar `pnpm-lock.yaml` rompe el CI.
10. **Tests de integración**: sin Docker fallan con error de conexión, no de compilación.

---

## 📚 Documentos relacionados

| Documento | Contenido |
|-----------|-----------|
| [`README.md`](../README.md) | Resumen, arranque rápido y stack |
| [`adr/README.md`](adr/README.md) | Registro de decisiones de arquitectura (contexto, alternativas, consecuencias) |
| [`database.md`](database.md) | Modelo entidad-relación, tablas, índices y reglas de datos |
| [`backend.md`](backend.md) | Spring Boot, JPA, servicios, controladores, índices |
| [`frontend.md`](frontend.md) | Angular, signals, Tailwind, testing y skills |
| [`api-conventions.md`](api-conventions.md) | Convenciones REST (desactualizado en errores y paginación) |
| [`configuration.md`](configuration.md) | Catálogo de variables, defaults, secretos y perfiles |
| [`deployment.md`](deployment.md) | Build, Docker, despliegue y CI |
| [`../terraform/README.md`](../terraform/README.md) | Infraestructura AWS en detalle |
| [`../AGENTS.md`](../AGENTS.md) | Reglas de trabajo para colaboradores y agentes |

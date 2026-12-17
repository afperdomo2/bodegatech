# Testing del backend — estado y referencia

> [← Documentación](../README.md) · [Backend](README.md)

> Documento vivo. Es la fuente de verdad versionada del testing del backend:
> inventario, convenciones, cobertura y deuda conocida. Los reportes de Gradle
> viven en `build/` (ignorado por Git) y son efímeros.
>
> **Frontend:** la suite de Vitest y su cobertura se documentan en
> [`docs/frontend/testing.md`](../frontend/testing.md).

Última actualización: **2026-12-05**

## 1. Estado actual

| Métrica | Valor |
|---|---|
| Archivos de test | 81 |
| Tests definidos | 640 |
| Tests ejecutados | 640 |
| Tests omitidos | 0 |
| Fallos | 0 |
| Tests unitarios | 440 |
| Tests de contrato HTTP | 98 |
| Tests de integración | 101 |
| Smoke | 1 |
| Cobertura de líneas (JaCoCo) | 95.9% |
| Cobertura de ramas (JaCoCo) | 85.6% |

Verificado con `./gradlew test jacocoTestReport jacocoTestCoverageVerification` (Docker en ejecución).
Duración aproximada: **90 s** incluyendo el reporte y la verificación de cobertura.

### Distribución por técnica

| Técnica | Tests | Dónde |
|---|---|---|
| Unitarios sin Mockito | 182 | SKU, paginación, ordenamiento, errores, límite de body, API key, entry points, rate limiting, Swagger, mappers, búsqueda, idempotencia, correlación y contrato de despliegue |
| Unitarios con Mockito | 258 | Servicios, controladores, auth, usuarios, imágenes y filtro de idempotencia |
| Contrato HTTP (`@WebMvcTest`) | 98 | Todos los controladores, incluidos auth, usuarios, límite de body, validación de longitudes y cabecera `Idempotency-Key` |
| Integración con Testcontainers | 101 | Repositorios, Specifications, Actuator, seguridad, rate limiting, autorización, idempotencia y seed |
| Smoke | 1 | Arranque del contexto completo |

## 2. Inventario de suites

### Unitarios (440)

| Archivo | Tests | Qué cubre |
|---|---|---|
| `common/util/SkuGeneratorTest` | 15 | Normalización, formato, reintentos, colisiones y reloj inyectado |
| `common/util/PaginationTest` | 6 | Página 1-based, límites estrictos de `page` y `size` |
| `common/util/SortingTest` | 3 | Whitelist de `sortBy`, desempate `createdAt` y rechazo de campos inválidos |
| `common/util/S3PresignedUrlGeneratorTest` | 6 | `fileKey`, extensión, expiración, DTO |
| `common/util/TrendCalculatorTest` | 4 | Variación porcentual con base cero y nulls |
| `common/specification/TextSearchTest` | 4 | Patrón `LIKE` nulo, vacío, normalizado y rechazo de `q` > 200 caracteres |
| `common/logging/LevelColorConverterTest` | 7 | Nivel → ANSI y respeto de `ansi.enabled` |
| `common/observability/RequestIdFilterTest` | 5 | Genera o reutiliza el id, valida la cabecera y limpia el MDC |
| `common/idempotency/IdempotencyKeysTest` | 4 | Formato de `Idempotency-Key` y huella SHA-256 de método, ruta y cuerpo |
| `common/idempotency/IdempotencyFilterTest` | 17 | Reserva, replay, 409 por cuerpo distinto o ejecución en curso, liberación en 4xx, `FAILED` en 5xx, carrera y cuerpo vacío |
| `common/idempotency/IdempotencyCleanupJobTest` | 1 | Purga de claves vencidas con reloj inyectado |
| `common/observability/BusinessMetricsTest` | 4 | Contador por tipo, gauges desde repositorios y fallo de BD |
| `common/exception/GlobalExceptionHandlerTest` | 37 | `ProblemDetail`, traducción de tipos, parámetros inválidos, 405/415/413, ramas de SpringDoc, errores de auth y 404 de ruta inexistente |
| `config/ApiKeyInterceptorTest` | 8 | Header `X-Internal-Api-Key`, 403 `ProblemDetail`, comparación en tiempo constante y clave vacía al arrancar |
| `config/RequestBodyLimitFilterTest` | 6 | Corta por `Content-Length` y por lectura `chunked`, respeta el límite exacto y deja pasar peticiones sin body |
| `config/RateLimitFilterTest` | 7 | Permite hasta el límite, responde 429 con `Retry-After` y `ProblemDetail`, separa IP/ruta, ignora preflight y se desactiva por configuración |
| `config/ClientIpResolverTest` | 5 | Header configurado, lista de valores, ausente, vacío y fallback a la IP del socket |
| `config/AwsS3ConfigTest` | 5 | Proveedor estático con claves, cadena por defecto de AWS sin ellas y timeouts explícitos del cliente |
| `config/DeploymentConfigValidatorTest` | 29 | CORS, S3, base de datos, `API_KEY` y `REMEMBER_ME_KEY` obligatorios y no vacíos en `prod`/`staging`; rechazo de placeholders `dev-only-*` y de placeholders sin resolver |
| `config/AdminBootstrapTest` | 4 | Creación idempotente del admin, credenciales faltantes y conflicto |
| `config/CustomUserDetailsServiceTest` | 3 | Carga por email, rol y cuenta desactivada |
| `config/RestAuthenticationEntryPointTest` | 1 | 401 `ProblemDetail` |
| `config/RestAccessDeniedHandlerTest` | 1 | 403 `ProblemDetail` |
| `config/SessionRevocationServiceTest` | 3 | Expiración de sesiones, exclusión de la actual y tokens de remember-me |
| `module/auth/AuthServiceTest` | 17 | Registro, login, sesión, remember-me, `/me`, perfil, cambio de contraseña, logout y conteo de intentos fallidos |
| `module/auth/LoginThrottleServiceTest` | 5 | Máximo de fallos, reset tras login correcto, contadores por email y configuración inválida |
| `module/user/UserServiceTest` | 12 | CRUD, soft delete, multi-rol, autoprotección y revocación |
| `module/product/ProductServiceTest` | 33 | Reglas de producto: SKU, barcode, stock, unidad, proveedor, estado y coste oculto a OPERADOR |
| `module/product/ProductControllerTest` | 13 | Delegación, envelope y ordenamiento |
| `module/product/ProductImageServiceTest` | 22 | Presigned, confirmación, principal, borrado S3, estados |
| `module/category/CategoryServiceTest` | 13 | Unicidad, 404, categoría en uso |
| `module/supplier/SupplierServiceTest` | 14 | Filtros, NIT único, CRUD |
| `module/warehouse/WarehouseServiceTest` | 14 | Filtros, código único, CRUD |
| `module/inventory/InventoryServiceTest` | 8 | Filtros, `lowStock`, cantidad disponible y coste oculto a OPERADOR |
| `module/inventorymovement/InventoryMovementServiceTest` | 23 | Entradas/salidas, stock insuficiente, detalles y ajustes restringidos |
| `module/dashboard/DashboardServiceTest` | 9 | Composición del resumen, serie con huecos, variación, actividad y valor oculto a OPERADOR |
| `config/openapi/ApiAccessOperationCustomizerTest` | 7 | Iconos al final del título, roles en descripción, `x-roles`, 403 y seguridad |
| `config/openapi/ApiAccessConsistencyTest` | 1 | `@ApiAccess` y `@PreAuthorize` coinciden en todos los endpoints |
| `module/report/ReportServiceTest` | 8 | Indicadores, rotación, serie diaria/semanal y tendencia del ranking |
| `module/unit/MeasurementUnitServiceTest` | 34 | Unidad base/derivada, inmutabilidad, conversiones |
| `module/inventory/mapper/InventoryMapperTest` | 7 | Cantidad disponible, stock bajo, URL pública y nulls |
| `module/inventorymovement/mapper/InventoryMovementMapperTest` | 7 | Resumen, detalles, URLs y nulls |
| `module/product/mapper/ProductMapperTest` | 8 | Relaciones, imágenes READY, URLs y nulls |

### Contrato HTTP (98)

| Archivo | Tests | Qué cubre |
|---|---|---|
| `common/health/HealthApiContractTest` | 1 | `/healthz` responde 200 `text/plain` para el ALB |
| `config/RequestBodyLimitApiContractTest` | 1 | Body > 1 MB responde 413 `payload-too-large` con filtros reales |
| `module/product/ProductApiContractTest` | 19 | Envelope, 201/204, 400 con `errors`, paginación y ordenamiento estrictos, `direction` sin distinguir mayúsculas, longitudes máximas, campo desconocido, 404, JSON inválido, get/update/stats |
| `module/category/CategoryApiContractTest` | 10 | 409 duplicado, 409 en uso, 404, nombre demasiado largo y caminos de éxito (list/get/create/update/delete/stats) |
| `module/product/InternalEndpointSecurityTest` | 3 | 403 sin/con API key errónea, 204 con la correcta |
| `module/supplier/SupplierApiContractTest` | 5 | list/create/get, NIT duplicado y teléfono demasiado largo |
| `module/warehouse/WarehouseApiContractTest` | 5 | list/create/get, código duplicado y código con formato inválido |
| `module/unit/MeasurementUnitApiContractTest` | 4 | list/create/get/related |
| `module/inventory/InventoryApiContractTest` | 4 | list con filtros, get y 404 |
| `module/inventorymovement/InventoryMovementApiContractTest` | 7 | create (con y sin `Idempotency-Key`), observaciones demasiado largas, get y stock insuficiente |
| `module/product/ProductImageApiContractTest` | 6 | presigned, confirm, set-main, get, delete y nombre de archivo demasiado largo |
| `common/observability/DemoErrorApiContractTest` | 1 | Endpoint de demo: 500 `ProblemDetail` en dev |
| `module/auth/AuthApiContractTest` | 17 | Registro, login, `/me`, perfil, contraseña (incluida longitud máxima), logout, 400, 401, 403, 405, 409, 415 y 429 |
| `module/user/UserApiContractTest` | 9 | Listado, stats, detalle, CRUD y errores |
| `module/dashboard/DashboardApiContractTest` | 3 | Envelope, 400 de `days` fuera de rango y 500 `ProblemDetail` |
| `module/report/ReportApiContractTest` | 3 | Envelope, 400 de `days` fuera de rango y 500 `ProblemDetail` |

### Integración (101)

| Archivo | Tests | Qué cubre |
|---|---|---|
| `module/product/ProductRepositoryTest` | 13 | `findAllActive/Inactive`, `findByIdActive`, barcode, `skuExists` y listados sin N+1 (conteo de sentencias) |
| `module/category/CategoryRepositoryTest` | 4 | `findByNameIgnoreCase`, `findByIdActive`, `countByCategoryId` |
| `module/unit/MeasurementUnitRepositoryTest` | 6 | `allExistAndActive`, unidad base por tipo, orden por factor |
| `module/inventory/InventoryRepositoryTest` | 5 | Producto-bodega, existencia, `findByIdRaw` |
| `module/product/ProductImageRepositoryTest` | 4 | `existsBy...`, listado por estado, `setAllImagesNotMain` y `countByStatus` |
| `module/inventory/SpecificationsTest` | 7 | `lowStock`, filtros de inventario, categoría y unidad |
| `module/inventorymovement/InventoryMovementRepositoryTest` | 2 | Movimientos con bodega, proveedor y conteo; detalle con productos, sin N+1 |
| `module/inventorymovement/InventoryMovementSpecificationsTest` | 5 | Filtros por documento, observaciones, bodega, proveedor y búsqueda vacía |
| `common/observability/ActuatorHealthIntegrationTest` | 7 | Health, liveness, readiness, Swagger, Prometheus y puerto de management |
| `common/idempotency/IdempotencyKeyRepositoryTest` | 5 | Clave compuesta, JSONB, rechazo de duplicado, misma clave en otra ruta y purga por `expires_at` |
| `common/idempotency/IdempotencyIntegrationTest` | 3 | Replay sin duplicar movimiento ni stock, cuerpo distinto → 409 y cabecera ausente → 400 |
| `module/auth/AuthSecurityIntegrationTest` | 7 | 401, registro/login, `/me`, perfil, contraseña propia, logout y CSRF |
| `module/auth/RateLimitIntegrationTest` | 1 | Ráfaga de login desde una IP: 429 del filtro real, `Retry-After` y cabecera CORS conservada |
| `module/user/UserSecurityIntegrationTest` | 5 | ADMIN/OPERADOR, creación y revocación de sesión |
| `config/EndpointAuthorizationIntegrationTest` | 12 | Matriz de los 4 roles: lectura, escritura, reportes, ajustes, valor oculto, `/healthz` público y ruta desconocida denegada por defecto |
| `config/openapi/OpenApiDocumentationIntegrationTest` | 1 | Leyenda, iconos y roles en el `/docs` real |
| `module/user/UserSpecificationsTest` | 1 | Filtros por rol, estado, búsqueda y eliminados |
| `module/user/UserRepositoryTest` | 2 | Búsqueda por email case-insensitive y rol |
| `module/dashboard/DashboardRepositoryTest` | 5 | Valor a costo, stock bajo, bodegas, serie diaria y actividad |
| `module/report/ReportRepositoryTest` | 5 | Ventanas actual/anterior, rupturas, serie y ranking |
| `seed/DevSeedChangelogIntegrationTest` | 1 | Aplica el changelog `dev` y valida counts, invariante de stock, stock bajo y fechas |

### Smoke (1)

| Archivo | Tests | Qué cubre |
|---|---|---|
| `BodegatechApplicationTests` | 1 | `contextLoads`: contexto, Liquibase, Hibernate y datasource |

## 3. Cobertura

### Por capa

| Capa | Estado | Observación |
|---|---|---|
| Servicios | ✅ Todos | Reglas de negocio y ramas de error |
| Utilidades | ✅ SKU, paginación, S3, API key | Sin dependencias de Spring |
| Manejo de errores | ✅ | `GlobalExceptionHandler` completo |
| Controladores | ✅ Auth y CRUD | Contrato HTTP por controlador; algunos listados aún no cubren update/delete/stats |
| Seguridad | ✅ | `SecurityConfig`, entry points, guards de sesión, CSRF, rate limiting, roles y revocación cubiertos por integración |
| Repositorios / Specifications | ✅ Todos | Queries propias contra PostgreSQL real |
| Mappers MapStruct | ✅ Product, Inventory, InventoryMovement | `*MapperImpl` generado excluido de JaCoCo |
| Entidades / getters | ⚠️ Indirecta | Sin lógica propia |

### JaCoCo

```bash
./gradlew test jacocoTestReport jacocoTestCoverageVerification
# → build/reports/jacoco/test/html/index.html
# → build/reports/jacoco/test/jacocoTestReport.xml
```

| Contador | Cobertura |
|---|---|
| Líneas | 95.9% (2281/2378) |
| Ramas | 85.6% (679/793) |
| Instrucciones | 96.2% (10280/10690) |
| Métodos | 93.2% (518/556) |
| Clases | 100% (106/106) |

El reporte excluye `**/*MapperImpl*.class` (código generado por MapStruct). Los
mappers con lógica propia (`ProductMapper`, `InventoryMapper`,
`InventoryMovementMapper`) sí se testean y sí cuentan.

**Umbral:** 85% de líneas y 75% de ramas, verificado por
`jacocoTestCoverageVerification` (también en CI). No es una meta de 100%; la
cobertura es un detector de zonas sin probar, no una garantía de corrección.

## 4. Convenciones

- **JUnit 6** (6.0.3) y **Mockito 5.20.0** vienen de `spring-boot-starter-test`;
  no añadir dependencias para unitarios.
- **AssertJ** es el estándar en archivos nuevos. `ProductServiceTest` conserva
  aserciones de JUnit por compatibilidad histórica.
- `@ExtendWith(MockitoExtension.class)` con strict stubs: un stub sin usar falla.
- Mockear **solo colaboradores externos** (repositorios, `S3Client`, `S3Presigner`,
  mapper). No mockear entidades, DTOs ni la clase bajo prueba.
- Objetos de valor reales cuando aplica (p. ej. `AwsProperties`).
- Nombres `<Clase>Test`; el paquete replica el módulo (`module.<módulo>`).
- No usar `*IT`: el proyecto tiene una sola tarea `test` y Docker es requisito
  de la suite completa. Si se separa, crear `integrationTest`.
- `@ParameterizedTest` para matrices de enums (movimientos, unidades).
- Contrato HTTP con `@WebMvcTest(controllers = ..., properties = "app.api-key=...")`,
  `MockMvc` y `@MockitoBean`.
- Integración: extender `AbstractPostgresIntegrationSupport`; el contenedor vive
  en `TestcontainersConfiguration` como `@Bean @ServiceConnection`. No declarar
  `@Container` estático por clase.
- No afirmar el SKU completo: `SkuGenerator` usa un `Clock` inyectado;
  afirmar formato y prefijo (`^LAP-ELE-[0-9A-F]{4}$`) o usar `Clock.fixed` para
  un valor exacto.
- **No testear código generado**: `*MapperImpl`, DTOs, entidades y getters.
  JaCoCo excluye `**/*MapperImpl*.class`. Los mappers con lógica propia
  (`InventoryMapper`, `InventoryMovementMapper`) sí se testean.

### Definición de terminado (DoD)

Un módulo, endpoint o corrección **no se considera terminado** si falta alguno:

- [ ] Servicio con reglas de negocio → `*ServiceTest` con camino feliz, límites y errores.
- [ ] Endpoint nuevo o modificado → `*ApiContractTest` con `@WebMvcTest` (éxito + error principal).
- [ ] `@Query`, repositorio o `Specification` nuevo → `*RepositoryTest` / `SpecificationsTest`.
- [ ] Bug corregido → test de regresión que falle sin el arreglo.
- [ ] `docs/backend/testing.md` actualizado: inventario, totales y cobertura.
- [ ] `./gradlew test` en verde (Docker para integración).

### Matriz de decisión

| Si el cambio… | Test que toca | Herramienta | ¿Docker? |
|---|---|---|---|
| Agrega o modifica una regla de negocio | `*ServiceTest` | Mockito | No |
| Agrega o cambia un endpoint/controlador | `*ApiContractTest` | `@WebMvcTest` + MockMvc | No |
| Agrega o cambia un `@Query`, repositorio o `Specification` | `*RepositoryTest` / `SpecificationsTest` | `@SpringBootTest` + Testcontainers | Sí |
| Corrige un bug | Test de regresión en la capa correspondiente | La que corresponda | Según capa |
| Solo toca documentación o configuración sin lógica | No aplica | — | — |

## 5. Comandos

### Atajos con Make

```bash
make test-backend          # suite completa del backend (verifica Docker)
make test-backend-coverage # suite + reporte y umbral JaCoCo (85/75)
make test-frontend         # Vitest, una sola pasada (sin watch)
make test                  # backend + frontend
```

### Cómo saber qué test estás ejecutando

| Si el archivo termina en… | Tipo | ¿Docker? |
|---|---|---|
| `*ServiceTest`, `*ControllerTest`, `*MapperTest` | Unitario | No |
| `SkuGeneratorTest`, `PaginationTest`, `SortingTest`, `GlobalExceptionHandlerTest`, `ApiKeyInterceptorTest`, `S3PresignedUrlGeneratorTest` | Unitario | No |
| `*ApiContractTest`, `*SecurityTest` | Contrato HTTP | No |
| `*RepositoryTest`, `SpecificationsTest` | Integración (repositorio) | Sí |
| `*IntegrationTest` | Integración (Actuator, seguridad y seed) | Sí |
| `*ApplicationTests` | Smoke | Sí |

> Los patrones de `--tests` se combinan con **OR** y van entre comillas. Para
> separar por tipo usa **el sufijo**, no el paquete: `module.product.*` mezcla
> unitarios, contrato y repositorio.

### Unitarios — 440 tests, sin Docker

```bash
./gradlew test \
  --tests "*ServiceTest" \
  --tests "*ControllerTest" \
  --tests "*MapperTest" \
  --tests "com.afperdomo.bodegatech.common.util.*" \
  --tests "com.afperdomo.bodegatech.common.exception.*" \
  --tests "com.afperdomo.bodegatech.common.idempotency.*" \
  --tests "com.afperdomo.bodegatech.config.*"
```

`*ServiceTest` también incluye `ProductImageServiceTest`.

### Contrato HTTP — 97 tests, sin Docker

```bash
./gradlew test \
  --tests "*ApiContractTest" \
  --tests "*SecurityTest"
```

### Repositorios y Specifications — 64 tests, con Docker

```bash
./gradlew test \
  --tests "*RepositoryTest" \
  --tests "*SpecificationsTest"
```

### Integración (Actuator, seguridad, rate limiting, autorización, idempotencia y seed) — 36 tests, con Docker

```bash
./gradlew test --tests "*IntegrationTest"
```

### Smoke — 1 test, con Docker

```bash
./gradlew test --tests "*ApplicationTests"
```

### Suite completa — 638 tests, con Docker

```bash
./gradlew test
```

### Un solo archivo o método

```bash
# Una clase
./gradlew test --tests "com.afperdomo.bodegatech.module.product.ProductServiceTest"

# Un método
./gradlew test --tests "com.afperdomo.bodegatech.module.product.ProductServiceTest.deleteProductNotFoundThrows"

# Compilar tests sin ejecutarlos
./gradlew testClasses
```

### Cobertura

```bash
# Suite completa + cobertura + umbral
./gradlew test jacocoTestReport jacocoTestCoverageVerification

# Cobertura de un subconjunto (ej. solo unitarios)
./gradlew test jacocoTestReport --tests "*ServiceTest"
```

Reportes:

| Reporte | Ruta |
|---|---|
| Tests (HTML) | `build/reports/tests/test/index.html` |
| Tests (XML) | `build/test-results/test/` |
| Cobertura (HTML) | `build/reports/jacoco/test/html/index.html` |
| Cobertura (XML) | `build/reports/jacoco/test/jacocoTestReport.xml` |

Si Gradle responde `UP-TO-DATE` y quieres forzar la ejecución:

```bash
./gradlew test jacocoTestReport --rerun-tasks
```

### Docker

Solo los tests marcados con “Sí” necesitan Docker. Basta con que el **daemon**
esté corriendo: Testcontainers levanta su propio PostgreSQL efímero. No hace
falta `docker compose -f compose.dev.yml up -d`; ese compose es para `bootRun`,
no para tests.

### Reporte advisory de suites

```bash
./scripts/check-testing.sh
./scripts/check-testing.sh --strict   # falla si un servicio no tiene *ServiceTest
```

## 6. Cómo añadir una suite

Antes de crear la suite, revisa la **Matriz de decisión**.

1. Crear `src/test/java/com/afperdomo/bodegatech/module/<módulo>/<Clase>Test.java`.
2. Usar `@ExtendWith(MockitoExtension.class)` para servicios; Mockito solo para
   colaboradores externos.
3. Cubrir camino feliz, límites y cada rama de error (`assertThatThrownBy`).
4. Ejecutar `./gradlew test --tests "...<Clase>Test"` antes de la suite completa.
5. Para persistencia, extender `AbstractPostgresIntegrationSupport`; no declarar
   contenedor propio.
6. Actualizar el inventario y los totales de este documento.

## 7. Observaciones y deuda conocida

- `SkuGenerator` usa un `Clock` inyectado; los tests son deterministas. La
  colisión en el mismo milisegundo sigue siendo posible si el reloj no avanza,
  pero ya no depende del reloj del sistema.
- `GlobalExceptionHandler.handleUnexpected` declara `throws Exception`; los
  tests deben declararlo.
- `ProductServiceTest` mezcla aserciones JUnit y Mockito; no se reescribió.
- `MeasurementUnitRepository.allExistAndActive` solo comprobaba que existiera al
  menos una unidad activa. Corregido con `countActiveByIdIn` + método default;
  el método no tenía usos en producción.
- `ProductImageRepository.setAllImagesNotMain` es `@Modifying` sin
  `clearAutomatically`; tras invocarlo hay que `flush()` + `clear()`.
- `PagedResponse.isLast` se expone como `isLast` mediante
  `@JsonProperty("isLast")`; el modelo TypeScript ya coincide.
- CI de backend: `.github/workflows/backend-ci.yml` ejecuta
  `./gradlew test jacocoTestReport jacocoTestCoverageVerification` en push/PR con Java 25 y Docker,
  y publica la cobertura en Codecov con OIDC (flag `backend`).
- CI de frontend: `.github/workflows/frontend-ci.yml` ejecuta `pnpm test:coverage` (tests + umbral)
  y publica la cobertura en Codecov con OIDC (flag `frontend`). Los badges del README muestran la
  rama `main`; ver [`adr/0017`](../adr/0017-publicacion-de-cobertura-en-codecov.md).
- El umbral de cobertura (85% líneas / 75% ramas) se verifica con
  `jacocoTestCoverageVerification` y aplica **solo al backend**. El frontend
  tiene su propio umbral en `docs/frontend/testing.md`, fijado sobre las
  métricas de `@vitest/coverage-v8`.
- N+1 en listados: `GET /api/products` corregido con `@EntityGraph` (categoría y
  unidad) y cubierto por tests que cuentan sentencias vía
  `hibernate.generate_statistics` (solo perfil `test`). Siguen pendientes
  `GET /api/inventories` (producto y bodega), `GET /api/movements` (bodega,
  proveedor y `details`) y `GET /api/users` (roles `EAGER`).

## 8. Mantenimiento de este documento

Actualizar cuando:

- Se añade o elimina una suite → inventario y totales de la sección 1.
- Cambia el número de tests → recalcular definidos/ejecutados y la distribución.
- Cambia la cobertura → actualizar la sección 3.
- Cambia una convención o un comando → secciones 4 y 5.
- Cambia la fecha de la cabecera.

Comandos para recalcular totales tras `./gradlew test`:

```bash
# Tests definidos
grep -ho 'tests="[0-9]*"' build/test-results/test/TEST-*.xml \
  | sed 's/[^0-9]//g' | paste -sd+ | bc

# Tests omitidos
grep -ho 'skipped="[0-9]*"' build/test-results/test/TEST-*.xml \
  | sed 's/[^0-9]//g' | paste -sd+ | bc

# Archivos de test
find src/test -name "*Test.java" -o -name "*Tests.java" | wc -l
```

# Testing del backend — estado y hoja de ruta

> Documento vivo. Actualizar la columna **Estado** de la hoja de ruta cuando se
> complete una iteración. Los reportes de Gradle son efímeros (`build/` está
> ignorado); este archivo es la fuente de verdad versionada.

Última actualización: **2026-11-30**

## 1. Estado actual

| Métrica | Valor |
|---|---|
| Archivos de test | 31 |
| Tests definidos | 265 |
| Tests ejecutados | 264 |
| Tests omitidos | 1 (`BodegatechApplicationTests`, `@Disabled`) |
| Fallos | 0 |
| Tests unitarios | 204 |
| Tests de contrato HTTP | 28 |
| Tests de integración | 32 (`ActuatorHealthIntegrationTest` + repositorios + specifications) |
| Módulos con tests unitarios | 7 de 7 |

Verificado con `./gradlew test` (Docker en ejecución, Testcontainers incluido).
Duración aproximada: **7 s** solo unitarios, **35 s** la suite completa.

### Distribución por técnica

| Técnica | Tests | Dónde |
|---|---|---|
| Unitarios sin Mockito | 31 | `SkuGeneratorTest`, `GlobalExceptionHandlerTest`, `ApiKeyInterceptorTest`, `PaginationTest` |
| Unitarios con Mockito | 173 | Servicios de todos los módulos, controladores e imágenes de producto |
| Contrato HTTP (`@WebMvcTest`) | 28 | Todos los controladores: producto, categoría, proveedor, bodega, unidad, inventario, movimientos, imágenes y callback interno |
| Integración con Testcontainers | 32 | Actuator + repositorios + specifications |
| Smoke | 1 (deshabilitado) | `BodegatechApplicationTests` |

## 2. Inventario de suites

| Archivo | Tipo | Tests | Qué cubre |
|---|---|---|---|
| `common/util/SkuGeneratorTest` | Puro | 13 | Normalización, formato, reintentos y colisiones de SKU |
| `common/util/PaginationTest` | Puro | 3 | Conversión de página 1-based de la API a 0-based de Spring Data |
| `common/exception/GlobalExceptionHandlerTest` | Puro | 10 | Contrato `ProblemDetail`: 400/404/409/500, `errors`, `timestamp` |
| `config/ApiKeyInterceptorTest` | Sin Mockito | 5 | Header `X-Internal-Api-Key`: ausente, erróneo, válido |
| `common/util/S3PresignedUrlGeneratorTest` | Mockito | 6 | `fileKey`, extensión, expiración, DTO |
| `module/product/ProductServiceTest` | Mockito | 29 | Reglas de producto: SKU, barcode, stock, unidad, proveedor, estado |
| `module/product/ProductControllerTest` | Mockito | 13 | Delegación, envelope y ordenamiento de listados |
| `module/product/ProductImageServiceTest` | Mockito | 22 | Presigned, confirmación, principal, borrado S3, estados |
| `module/category/CategoryServiceTest` | Mockito | 13 | Unicidad, 404, categoría en uso |
| `module/supplier/SupplierServiceTest` | Mockito | 14 | Filtros, NIT único, CRUD |
| `module/warehouse/WarehouseServiceTest` | Mockito | 14 | Filtros, código único, CRUD |
| `module/inventory/InventoryServiceTest` | Mockito | 7 | Filtros, `lowStock`, cantidad disponible |
| `module/inventorymovement/InventoryMovementServiceTest` | Mockito | 21 | Entradas/salidas, stock insuficiente, detalles |
| `module/unit/MeasurementUnitServiceTest` | Mockito | 34 | Unidad base/derivada, inmutabilidad, conversiones |
| `module/product/ProductApiContractTest` | Contrato HTTP | 6 | Envelope, 201/204, 400 con `errors`, 404, JSON inválido |
| `module/category/CategoryApiContractTest` | Contrato HTTP | 3 | 409 duplicado, 409 en uso con propiedades, 404 |
| `module/product/InternalEndpointSecurityTest` | Contrato HTTP | 3 | 403 sin/con API key errónea, 204 con la correcta |
| `module/supplier/SupplierApiContractTest` | Contrato HTTP | 3 | list 200, create 201, NIT duplicado 409 |
| `module/warehouse/WarehouseApiContractTest` | Contrato HTTP | 3 | list 200, create 201, código duplicado 409 |
| `module/unit/MeasurementUnitApiContractTest` | Contrato HTTP | 3 | list 200, create 201, `/{id}/related` 200 |
| `module/inventory/InventoryApiContractTest` | Contrato HTTP | 2 | list 200 con filtros, detalle 404 |
| `module/inventorymovement/InventoryMovementApiContractTest` | Contrato HTTP | 2 | create 201, stock insuficiente 409 |
| `module/product/ProductImageApiContractTest` | Contrato HTTP | 3 | presigned 201, confirm 200, set-main 204 |
| `module/product/ProductRepositoryTest` | Integración | 6 | `findAllActive/Inactive`, `findByIdActive`, barcode, `skuExists` |
| `module/category/CategoryRepositoryTest` | Integración | 4 | `findByNameIgnoreCase`, `findByIdActive`, `countByCategoryId` |
| `module/unit/MeasurementUnitRepositoryTest` | Integración | 6 | `allExistAndActive`, unidad base por tipo, orden por factor |
| `module/inventory/InventoryRepositoryTest` | Integración | 4 | Búsqueda producto-bodega, existencia, `findByIdRaw` |
| `module/product/ProductImageRepositoryTest` | Integración | 3 | `existsBy...`, listado por estado, `setAllImagesNotMain` |
| `module/inventory/SpecificationsTest` | Integración | 5 | `lowStock`, filtros de inventario, categoría y unidad |
| `common/observability/ActuatorHealthIntegrationTest` | Integración | 4 | Health, liveness, readiness y Swagger |
| `BodegatechApplicationTests` | Smoke | 1 (skip) | `contextLoads` — deshabilitado |

### Cobertura por capa

| Capa | Estado | Observación |
|---|---|---|
| Servicios | ✅ Todos | Reglas de negocio y ramas de error |
| Utilidades | ✅ SKU, S3, API key | Sin dependencias de Spring |
| Manejo de errores | ✅ | `GlobalExceptionHandler` completo |
| Controladores | ✅ Todos | Contrato HTTP de todos los controladores (iteración 2b) |
| Repositorios / Specifications | ✅ Todos | Queries propias y Specifications cubiertas con PostgreSQL real |
| Mappers MapStruct | ❌ | Se validan indirectamente |
| Entidades / getters | ❌ | Sin lógica propia |

## 3. Convenciones

- **JUnit 6** (6.0.3) y **Mockito 5.20.0** vienen de `spring-boot-starter-test`;
  no añadir dependencias para unitarios.
- **AssertJ** es el estándar en archivos nuevos. `ProductServiceTest` conserva
  aserciones de JUnit por compatibilidad histórica.
- `@ExtendWith(MockitoExtension.class)` con strict stubs: un stub sin usar falla.
- Mockear **solo colaboradores externos** (repositorios, `S3Client`, `S3Presigner`,
  mapper). No mockear entidades, DTOs ni la clase bajo prueba.
- Objetos de valor reales cuando aplica (p. ej. `AwsProperties` en
  `ProductImageServiceTest`).
- Nombres `<Clase>Test`; el paquete replica el módulo (`module.<módulo>`), como
  ya hace `ProductServiceTest`.
- No usar `*IT`: el proyecto tiene una sola tarea `test` y Docker es requisito
  de la suite completa. Si en el futuro se separa, crear `integrationTest`.
- `@ParameterizedTest` para matrices de enums (tipos de movimiento, tipos de unidad).
- Contrato HTTP con `@WebMvcTest(controllers = ..., properties = "app.api-key=...")`,
  `MockMvc` y `@MockitoBean`. No usa base de datos ni servidor real; no sustituir
  por `@SpringBootTest` salvo que se quiera probar la pila completa.
- Integración: extender `AbstractPostgresIntegrationSupport`; el contenedor vive
  en `TestcontainersConfiguration` como `@Bean @ServiceConnection`. No declarar
  `@Container` estático por clase.
- No afirmar el SKU completo: `SkuGenerator` usa `System.currentTimeMillis()`;
  afirmar formato y prefijo (`^LAP-ELE-[0-9A-F]{4}$`).

### Definición de terminado (DoD) por módulo

Un módulo, endpoint o corrección **no se considera terminado** si falta alguno de estos puntos:

- [ ] Servicio con reglas de negocio → `*ServiceTest` con camino feliz, límites y errores.
- [ ] Endpoint nuevo o modificado → `*ApiContractTest` con `@WebMvcTest` (éxito + error principal).
- [ ] `@Query`, repositorio o `Specification` nuevo → `*RepositoryTest` / `SpecificationsTest` con Testcontainers.
- [ ] Bug corregido → test de regresión que falle sin el arreglo.
- [ ] `docs/testing.md` actualizado: inventario, totales y hoja de ruta.
- [ ] `./gradlew test` en verde (Docker para la parte de integración).

### Matriz de decisión

| Si el cambio… | Test que toca | Herramienta | ¿Docker? |
|---|---|---|---|
| Agrega o modifica una regla de negocio | `*ServiceTest` | Mockito | No |
| Agrega o cambia un endpoint/controlador | `*ApiContractTest` | `@WebMvcTest` + MockMvc | No |
| Agrega o cambia un `@Query`, repositorio o `Specification` | `*RepositoryTest` / `SpecificationsTest` | `@SpringBootTest` + Testcontainers | Sí |
| Corrige un bug | Test de regresión en la suite de esa capa | La que corresponda | Según capa |
| Solo toca documentación o configuración sin lógica | No aplica | — | — |

## 4. Comandos

```bash
# Compilar tests sin ejecutarlos
./gradlew testClasses

# Una clase o paquete (sin Docker)
./gradlew test --tests "com.afperdomo.bodegatech.module.category.*"
./gradlew test --tests "com.afperdomo.bodegatech.common.util.SkuGeneratorTest"

# Varios paquetes a la vez (sin Docker; excluye common.observability)
./gradlew test \
  --tests "com.afperdomo.bodegatech.common.util.*" \
  --tests "com.afperdomo.bodegatech.common.exception.*" \
  --tests "com.afperdomo.bodegatech.config.*" \
  --tests "com.afperdomo.bodegatech.module.*"

# Suite completa (requiere Docker por Testcontainers)
./gradlew test

# Reporte HTML de la última corrida
# → build/reports/tests/test/index.html

# Reporte advisory de suites por módulo (servicios y contratos)
./scripts/check-testing.sh
./scripts/check-testing.sh --strict   # falla si un servicio no tiene *ServiceTest
```

Prerequisito de la suite completa:

```bash
docker compose -f compose.dev.yml up -d
```

> `jacocoTestReport` **no existe todavía**: `build.gradle` no aplica el plugin.
> Los comandos de `docs/backend.md` y `docs/deployment.md` que lo usan están
> desactualizados.

## 5. Hoja de ruta por iteraciones

| # | Iteración | Tipo | Tests | Archivos | Dependencia nueva | Docker | Estado |
|---|---|---|---|---|---|---|---|
| 1 | Unitarios puros + mocks | Unitario | 161 | 11 nuevos + 1 ampliado | No | No | ✅ Completada |
| 2 | Contrato HTTP | `@WebMvcTest` | 12 | 3 | Sí (añadida) | No | ✅ Completada |
| 2b | Contrato HTTP restante | `@WebMvcTest` | 16 | 6 | No | No | ✅ Completada |
| 3a | Persistencia (product, category, unit) | Testcontainers | 16 | 3 | No | Sí | ✅ Completada |
| 3b | Persistencia (inventory, images, specs) | Testcontainers | 12 | 3 | No | Sí | ✅ Completada |
| 4 | Infra de testing | Build/docs | 0 | 3–4 mod | No | No | ⬜ Pendiente |

### Iteración 2 — Contrato HTTP (12 tests) — ✅ Completada

| Archivo | Tests | Qué aporta |
|---|---|---|
| `module/product/ProductApiContractTest` | 6 | Envelope, 201/204, 400 con `errors`, 404, enum inválido |
| `module/category/CategoryApiContractTest` | 3 | 409 duplicado, 409 categoría en uso, 404 |
| `module/product/InternalEndpointSecurityTest` | 3 | 403 sin/con API key incorrecta, 204 con la correcta |

Requisitos:

- Dependencia añadida: `testImplementation 'org.springframework.boot:spring-boot-webmvc-test'`
  (sin versión; la gestiona el BOM). En Boot 4 `@WebMvcTest` salió de
  `spring-boot-test-autoconfigure`.
- Usar `@MockitoBean` (`org.springframework.test.context.bean.override.mockito.MockitoBean`);
  `@MockBean` ya no existe en Boot 4.
- Paquete del slice: `org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest`.
- Incluye `WebConfig` + `ApiKeyInterceptor` reales; definir `app.api-key`.

### Iteración 2b — Contrato HTTP restante (16 tests) — ✅ Completada

Cubre los controladores que solo tenían unitarios de servicio. No requiere
dependencias nuevas ni Docker.

| Archivo | Tests | Casos |
|---|---|---|
| `module/supplier/SupplierApiContractTest` | 3 | list 200, create 201, NIT duplicado 409 |
| `module/warehouse/WarehouseApiContractTest` | 3 | list 200, create 201, código duplicado 409 |
| `module/unit/MeasurementUnitApiContractTest` | 3 | list 200, create 201, `/{id}/related` 200 |
| `module/inventory/InventoryApiContractTest` | 2 | list 200 con filtros, detalle 404 |
| `module/inventorymovement/InventoryMovementApiContractTest` | 2 | create 201, stock insuficiente 409 |
| `module/product/ProductImageApiContractTest` | 3 | presigned 201, confirm 200, set-main 204 |

Se pueden agrupar varios controladores en un mismo `@WebMvcTest` para compartir
contexto, a costa de un archivo con más responsabilidades.

### Iteración 3a — Persistencia (16 tests) — ✅ Completada

| Archivo | Tests | Qué aporta |
|---|---|---|
| `module/product/ProductRepositoryTest` | 6 | `findAllActive/Inactive`, `findByIdActive`, barcode, `skuExists` |
| `module/category/CategoryRepositoryTest` | 4 | `findByNameIgnoreCase`, `findByIdActive`, `countByCategoryId` |
| `module/unit/MeasurementUnitRepositoryTest` | 6 | `allExistAndActive`, unidad base por tipo, orden por factor |

### Iteración 3b — Persistencia restante (12 tests) — ✅ Completada

| Archivo | Tests | Qué aporta |
|---|---|---|
| `module/inventory/InventoryRepositoryTest` | 4 | Búsqueda producto-bodega, existencia, `findByIdRaw` |
| `module/product/ProductImageRepositoryTest` | 3 | `existsBy...`, listado por estado, `setAllImagesNotMain` |
| `module/inventory/SpecificationsTest` | 5 | `lowStock`, filtros y specifications de categoría/unidad |

Requisitos:

- Sin dependencias nuevas: ya están `testcontainers-postgresql`,
  `testcontainers-junit-jupiter` y `spring-boot-testcontainers`.
- Patrón: extender `AbstractPostgresIntegrationSupport`. El contenedor es un
  `@Bean @ServiceConnection` en `TestcontainersConfiguration`, compartido por el
  contexto y gestionado por Spring Boot.
- No declarar `@Container` estático por clase: cada clase arrancaría un puerto
  distinto y el contexto cacheado apuntaría a un contenedor ya detenido.
- `@Transactional` en la base para revertir cada test.
- `ProductImageRepository.setAllImagesNotMain` es un bulk update: hacer
  `entityManager.flush()` + `clear()` antes de releer el estado.
- No usar `@DataJpaTest` sin más: ese slice no importa Liquibase en Boot 4 y el
  esquema no existiría. Si se prefiere, añadir `spring-boot-data-jpa-test` +
  `@ImportAutoConfiguration(LiquibaseAutoConfiguration.class)`.

### Iteración 4 — Infraestructura de testing

| Cambio | Qué hace |
|---|---|
| `build.gradle` | Plugin `jacoco` + tarea `jacocoTestReport` (HTML/XML), sin umbral inicial |
| `src/test/resources/application-test.yml` | `app.api-key`, AWS falso, CORS y logging para tests |
| `BodegatechApplicationTests` | Reactivar con Testcontainers o eliminar (hoy `@Disabled`) |
| `docs/backend.md`, `docs/deployment.md` | Corregir los comandos de JaCoCo |
| `README.md` | Actualizar la lista de suites (el enlace a este documento ya existe) |

JaCoCo es un **plugin de Gradle**, no una librería de test. No añadir umbral
hasta medir una línea base.

## 6. ¿Qué falta y qué aporta cada cosa?

| Gap | Riesgo actual | Iteración |
|---|---|---|
| Cobertura medible | No hay número objetivo ni reporte | 4 |
| Perfil de test dedicado | `@ActiveProfiles("test")` no tiene archivo propio | 4 |
| Smoke test | `contextLoads` nunca corre | 4 |

## 7. Observaciones conocidas

- `SkuGenerator` usa `System.currentTimeMillis()`: dos colisiones en el mismo
  milisegundo generan el mismo candidato. Es un bug latente; los tests validan
  el contrato actual (3 intentos), no la unicidad temporal.
- `GlobalExceptionHandler.handleUnexpected` declara `throws Exception`; los
  tests deben declararlo.
- `ProductServiceTest` mezcla aserciones JUnit y Mockito; no se reescribió.
- `MeasurementUnitRepository.allExistAndActive` solo comprobaba que existiera al
  menos una unidad activa. Corregido en 3a con `countActiveByIdIn` + método
  default; el método no tenía usos en producción.
- `ProductImageRepository.setAllImagesNotMain` es `@Modifying` sin
  `clearAutomatically`; tras invocarlo hay que `flush()` + `clear()` para leer el
  estado real. Documentado en 3b.
- `PagedResponse.isLast` se serializa como `last` (el getter `isLast()` pierde el
  prefijo `is`). El modelo TypeScript declara `isLast` pero calcula el valor por
  su cuenta, así que hoy no rompe. Si se quiere alinear, añadir
  `@JsonProperty("isLast")` al campo y actualizar el test de contrato.
- No hay CI de backend: `.github/workflows/frontend-ci.yml` solo cubre `frontend/`.
  El estado de las pruebas se verifica localmente.
- `docs/api-conventions.md` sigue desactualizado en errores y paginación; este
  documento no lo corrige.

## 8. Cómo añadir una suite

Antes de crear la suite, revisa la **Matriz de decisión** de la sección 3.

1. Crear `src/test/java/com/afperdomo/bodegatech/module/<módulo>/<Clase>Test.java`.
2. Usar `@ExtendWith(MockitoExtension.class)` para servicios; Mockito solo para
   colaboradores externos.
3. Cubrir camino feliz, límites y cada rama de error (`assertThatThrownBy`).
4. Ejecutar `./gradlew test --tests "...<Clase>Test"` antes de la suite completa.
5. Para persistencia, extender `AbstractPostgresIntegrationSupport`; no declarar
   contenedor propio.
6. Actualizar la tabla de la sección 2 y la hoja de ruta de la sección 5.

## 9. Mantenimiento de este documento

Actualizar cuando:

- Se añade o elimina una suite → fila en la sección 2 y totales de la sección 1.
- Cambia el número de tests → recalcular definidos/ejecutados y la distribución por técnica.
- Se completa una iteración → cambiar `⬜ Pendiente` por `✅ Completada` en la sección 5.
- Cambia una convención o un comando → secciones 3 y 4.
- Se cierra un gap → sección 6.
- Cambia la fecha de la cabecera (`Última actualización`).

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

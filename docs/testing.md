# Testing del backend — estado y referencia

> Documento vivo. Es la fuente de verdad versionada del testing del backend:
> inventario, convenciones, cobertura y deuda conocida. Los reportes de Gradle
> viven en `build/` (ignorado por Git) y son efímeros.
>
> **Frontend:** la suite de Vitest y su cobertura se documentan en
> [`docs/frontend-testing.md`](frontend-testing.md).

Última actualización: **2026-12-01**

## 1. Estado actual

| Métrica | Valor |
|---|---|
| Archivos de test | 50 |
| Tests definidos | 419 |
| Tests ejecutados | 419 |
| Tests omitidos | 0 |
| Fallos | 0 |
| Tests unitarios | 298 |
| Tests de contrato HTTP | 69 |
| Tests de integración | 51 |
| Smoke | 1 |
| Cobertura de líneas (JaCoCo) | 95.3% |
| Cobertura de ramas (JaCoCo) | 86.2% |

Verificado con `./gradlew test jacocoTestReport` (Docker en ejecución).
Duración aproximada: **65 s** solo tests, **70 s** incluyendo el reporte.

### Distribución por técnica

| Técnica | Tests | Dónde |
|---|---|---|
| Unitarios sin Mockito | 76 | SKU, paginación, errores, API key, entry points y mappers |
| Unitarios con Mockito | 222 | Servicios, controladores, auth, usuarios e imágenes |
| Contrato HTTP (`@WebMvcTest`) | 69 | Todos los controladores, incluidos auth y usuarios |
| Integración con Testcontainers | 51 | Repositorios, Specifications, Actuator, seguridad y usuarios |
| Smoke | 1 | Arranque del contexto completo |

## 2. Inventario de suites

### Unitarios (298)

| Archivo | Tests | Qué cubre |
|---|---|---|
| `common/util/SkuGeneratorTest` | 15 | Normalización, formato, reintentos, colisiones y reloj inyectado |
| `common/util/PaginationTest` | 3 | Página 1-based de la API a 0-based de Spring Data |
| `common/util/S3PresignedUrlGeneratorTest` | 6 | `fileKey`, extensión, expiración, DTO |
| `common/exception/GlobalExceptionHandlerTest` | 29 | `ProblemDetail`, traducción de tipos, ramas de SpringDoc y errores de auth |
| `config/ApiKeyInterceptorTest` | 5 | Header `X-Internal-Api-Key` |
| `config/AdminBootstrapTest` | 4 | Creación idempotente del admin, credenciales faltantes y conflicto |
| `config/CustomUserDetailsServiceTest` | 3 | Carga por email, rol y cuenta desactivada |
| `config/RestAuthenticationEntryPointTest` | 1 | 401 `ProblemDetail` |
| `config/RestAccessDeniedHandlerTest` | 1 | 403 `ProblemDetail` |
| `config/SessionRevocationServiceTest` | 3 | Expiración de sesiones, exclusión de la actual y tokens de remember-me |
| `module/auth/AuthServiceTest` | 15 | Registro, login, sesión, remember-me, `/me`, perfil, cambio de contraseña y logout |
| `module/user/UserServiceTest` | 12 | CRUD, soft delete, multi-rol, autoprotección y revocación |
| `module/product/ProductServiceTest` | 33 | Reglas de producto: SKU, barcode, stock, unidad, proveedor, estado |
| `module/product/ProductControllerTest` | 13 | Delegación, envelope y ordenamiento |
| `module/product/ProductImageServiceTest` | 22 | Presigned, confirmación, principal, borrado S3, estados |
| `module/category/CategoryServiceTest` | 13 | Unicidad, 404, categoría en uso |
| `module/supplier/SupplierServiceTest` | 14 | Filtros, NIT único, CRUD |
| `module/warehouse/WarehouseServiceTest` | 14 | Filtros, código único, CRUD |
| `module/inventory/InventoryServiceTest` | 7 | Filtros, `lowStock`, cantidad disponible |
| `module/inventorymovement/InventoryMovementServiceTest` | 21 | Entradas/salidas, stock insuficiente, detalles |
| `module/dashboard/DashboardServiceTest` | 8 | Composición del resumen, serie con huecos, variación y actividad |
| `module/unit/MeasurementUnitServiceTest` | 34 | Unidad base/derivada, inmutabilidad, conversiones |
| `module/inventory/mapper/InventoryMapperTest` | 7 | Cantidad disponible, stock bajo, URL pública y nulls |
| `module/inventorymovement/mapper/InventoryMovementMapperTest` | 7 | Resumen, detalles, URLs y nulls |
| `module/product/mapper/ProductMapperTest` | 8 | Relaciones, imágenes READY, URLs y nulls |

### Contrato HTTP (69)

| Archivo | Tests | Qué cubre |
|---|---|---|
| `module/product/ProductApiContractTest` | 9 | Envelope, 201/204, 400 con `errors`, 404, JSON inválido, get/update/stats |
| `module/category/CategoryApiContractTest` | 9 | 409 duplicado, 409 en uso, 404 y caminos de éxito (list/get/create/update/delete/stats) |
| `module/product/InternalEndpointSecurityTest` | 3 | 403 sin/con API key errónea, 204 con la correcta |
| `module/supplier/SupplierApiContractTest` | 4 | list/create/get y NIT duplicado |
| `module/warehouse/WarehouseApiContractTest` | 4 | list/create/get y código duplicado |
| `module/unit/MeasurementUnitApiContractTest` | 4 | list/create/get/related |
| `module/inventory/InventoryApiContractTest` | 3 | list con filtros, get y 404 |
| `module/inventorymovement/InventoryMovementApiContractTest` | 3 | create, get y stock insuficiente |
| `module/product/ProductImageApiContractTest` | 5 | presigned, confirm, set-main, get y delete |
| `module/auth/AuthApiContractTest` | 13 | Registro, login, `/me`, perfil, contraseña, logout, 400, 401, 403 y 409 |
| `module/user/UserApiContractTest` | 9 | Listado, stats, detalle, CRUD y errores |
| `module/dashboard/DashboardApiContractTest` | 3 | Envelope, acotado de `days` y 500 `ProblemDetail` |

### Integración (51)

| Archivo | Tests | Qué cubre |
|---|---|---|
| `module/product/ProductRepositoryTest` | 6 | `findAllActive/Inactive`, `findByIdActive`, barcode, `skuExists` |
| `module/category/CategoryRepositoryTest` | 4 | `findByNameIgnoreCase`, `findByIdActive`, `countByCategoryId` |
| `module/unit/MeasurementUnitRepositoryTest` | 6 | `allExistAndActive`, unidad base por tipo, orden por factor |
| `module/inventory/InventoryRepositoryTest` | 4 | Producto-bodega, existencia, `findByIdRaw` |
| `module/product/ProductImageRepositoryTest` | 3 | `existsBy...`, listado por estado, `setAllImagesNotMain` |
| `module/inventory/SpecificationsTest` | 5 | `lowStock`, filtros de inventario, categoría y unidad |
| `common/observability/ActuatorHealthIntegrationTest` | 4 | Health, liveness, readiness y Swagger |
| `module/auth/AuthSecurityIntegrationTest` | 7 | 401, registro/login, `/me`, perfil, contraseña propia, logout y CSRF |
| `module/user/UserSecurityIntegrationTest` | 5 | ADMIN/OPERADOR, creación y revocación de sesión |
| `module/user/UserSpecificationsTest` | 1 | Filtros por rol, estado, búsqueda y eliminados |
| `module/user/UserRepositoryTest` | 1 | Búsqueda por email case-insensitive y rol |
| `module/dashboard/DashboardRepositoryTest` | 5 | Valor a costo, stock bajo, bodegas, serie diaria y actividad |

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
| Seguridad | ✅ | `SecurityConfig`, entry points, guards de sesión, CSRF, roles y revocación cubiertos por integración |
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
| Líneas | 95.3% (1547/1624) |
| Ramas | 86.2% (450/522) |
| Instrucciones | 95.8% |
| Métodos | 93.0% (359/386) |
| Clases | 100% (68/68) |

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
- [ ] `docs/testing.md` actualizado: inventario, totales y cobertura.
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
| `SkuGeneratorTest`, `PaginationTest`, `GlobalExceptionHandlerTest`, `ApiKeyInterceptorTest`, `S3PresignedUrlGeneratorTest` | Unitario | No |
| `*ApiContractTest`, `*SecurityTest` | Contrato HTTP | No |
| `*RepositoryTest`, `SpecificationsTest` | Integración (repositorio) | Sí |
| `*IntegrationTest` | Integración (Actuator) | Sí |
| `*ApplicationTests` | Smoke | Sí |

> Los patrones de `--tests` se combinan con **OR** y van entre comillas. Para
> separar por tipo usa **el sufijo**, no el paquete: `module.product.*` mezcla
> unitarios, contrato y repositorio.

### Unitarios — 298 tests, sin Docker

```bash
./gradlew test \
  --tests "*ServiceTest" \
  --tests "*ControllerTest" \
  --tests "*MapperTest" \
  --tests "com.afperdomo.bodegatech.common.util.*" \
  --tests "com.afperdomo.bodegatech.common.exception.*" \
  --tests "com.afperdomo.bodegatech.config.*"
```

`*ServiceTest` también incluye `ProductImageServiceTest`.

### Contrato HTTP — 69 tests, sin Docker

```bash
./gradlew test \
  --tests "*ApiContractTest" \
  --tests "*SecurityTest"
```

### Repositorios y Specifications — 30 tests, con Docker

```bash
./gradlew test \
  --tests "*RepositoryTest" \
  --tests "*SpecificationsTest"
```

### Integración (Actuator y seguridad) — 16 tests, con Docker

```bash
./gradlew test --tests "*IntegrationTest"
```

### Smoke — 1 test, con Docker

```bash
./gradlew test --tests "*ApplicationTests"
```

### Suite completa — 419 tests, con Docker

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
  `./gradlew test jacocoTestReport` en push/PR con Java 25 y Docker.
- El umbral de cobertura (85% líneas / 75% ramas) se verifica con
  `jacocoTestCoverageVerification` y aplica **solo al backend**. El frontend
  tiene su propio umbral en `docs/frontend-testing.md`, fijado sobre las
  métricas de `@vitest/coverage-v8`.
- `docs/api-conventions.md` sigue desactualizado en errores y paginación.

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
